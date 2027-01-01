use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jfloatArray, jint, jintArray, jlong, jstring, JNI_FALSE};
use jni::JNIEnv;

// Piece indices: 0=P, 1=N, 2=B, 3=R, 4=Q, 5=K (White), 6..11 (Black)
const WP: usize = 0;
const WN: usize = 1;
const WB: usize = 2;
const WR: usize = 3;
const WQ: usize = 4;
const WK: usize = 5;
const BP: usize = 6;
const BN: usize = 7;
const BB: usize = 8;
const BR: usize = 9;
const BQ: usize = 10;
const BK: usize = 11;

const FILE_A: u64 = 0x0101_0101_0101_0101;
const FILE_B: u64 = FILE_A << 1;
const FILE_G: u64 = FILE_A << 6;
const FILE_H: u64 = FILE_A << 7;
const NOT_FILE_A: u64 = !FILE_A;
const NOT_FILE_AB: u64 = !(FILE_A | FILE_B);
const NOT_FILE_H: u64 = !FILE_H;
const NOT_FILE_GH: u64 = !(FILE_G | FILE_H);

const CASTLE_WK: u8 = 1;
const CASTLE_WQ: u8 = 2;
const CASTLE_BK: u8 = 4;
const CASTLE_BQ: u8 = 8;

const PIECE_VALUES_PAWNS: [i32; 6] = [1, 3, 3, 5, 9, 100];
const PIECE_VALUES_CP: [i32; 6] = [100, 320, 330, 500, 900, 20000];

const MATE_SCORE: i32 = 29_000;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
struct Move16 {
    from: u8,
    to: u8,
    promo: u8, // 0=none, 1=N, 2=B, 3=R, 4=Q
}

impl Move16 {
    #[inline]
    fn pack(self) -> u32 {
        (self.from as u32) | ((self.to as u32) << 6) | ((self.promo as u32) << 12)
    }

    fn from_uci(uci: &str) -> Option<Self> {
        let bytes = uci.trim().as_bytes();
        if bytes.len() < 4 {
            return None;
        }
        let f1 = bytes[0].wrapping_sub(b'a');
        let r1 = bytes[1].wrapping_sub(b'1');
        let f2 = bytes[2].wrapping_sub(b'a');
        let r2 = bytes[3].wrapping_sub(b'1');
        if f1 >= 8 || r1 >= 8 || f2 >= 8 || r2 >= 8 {
            return None;
        }
        let promo = if bytes.len() >= 5 {
            match bytes[4].to_ascii_lowercase() {
                b'n' => 1,
                b'b' => 2,
                b'r' => 3,
                b'q' => 4,
                _ => 0,
            }
        } else {
            0
        };
        Some(Move16 {
            from: r1 * 8 + f1,
            to: r2 * 8 + f2,
            promo,
        })
    }
}

#[derive(Clone, Copy, Default)]
struct Board64 {
    bb: [u64; 12],
    white_occ: u64,
    black_occ: u64,
    all_occ: u64,
    white_to_move: bool,
    castling: u8,
    ep_sq: i8, // -1 if none, else 0..63
}

impl Board64 {
    fn from_fen(fen: &str) -> Option<Self> {
        let mut parts = fen.split_whitespace();
        let placement = parts.next()?;
        let stm = parts.next().unwrap_or("w");
        let castling_str = parts.next().unwrap_or("-");
        let ep_str = parts.next().unwrap_or("-");

        let mut b = Board64 {
            white_to_move: stm == "w",
            ep_sq: -1,
            ..Default::default()
        };

        let mut rank: i32 = 7;
        let mut file: i32 = 0;
        for ch in placement.chars() {
            match ch {
                '/' => {
                    rank -= 1;
                    file = 0;
                    if rank < 0 {
                        break;
                    }
                }
                '1'..='8' => {
                    file += (ch as i32) - ('0' as i32);
                }
                _ => {
                    if !(0..8).contains(&rank) || !(0..8).contains(&file) {
                        return None;
                    }
                    let sq = (rank * 8 + file) as u32;
                    let bit = 1u64 << sq;
                    let idx = match ch {
                        'P' => WP,
                        'N' => WN,
                        'B' => WB,
                        'R' => WR,
                        'Q' => WQ,
                        'K' => WK,
                        'p' => BP,
                        'n' => BN,
                        'b' => BB,
                        'r' => BR,
                        'q' => BQ,
                        'k' => BK,
                        _ => return None,
                    };
                    b.bb[idx] |= bit;
                    file += 1;
                }
            }
        }

        for ch in castling_str.chars() {
            match ch {
                'K' => b.castling |= CASTLE_WK,
                'Q' => b.castling |= CASTLE_WQ,
                'k' => b.castling |= CASTLE_BK,
                'q' => b.castling |= CASTLE_BQ,
                _ => {}
            }
        }

        let ep_bytes = ep_str.as_bytes();
        if ep_bytes.len() == 2 && ep_bytes[0] >= b'a' && ep_bytes[0] <= b'h' && ep_bytes[1] >= b'1' && ep_bytes[1] <= b'8' {
            let ef = ep_bytes[0] - b'a';
            let er = ep_bytes[1] - b'1';
            b.ep_sq = (er * 8 + ef) as i8;
        }

        b.refresh_occ();
        Some(b)
    }

    #[inline]
    fn refresh_occ(&mut self) {
        self.white_occ = self.bb[WP] | self.bb[WN] | self.bb[WB] | self.bb[WR] | self.bb[WQ] | self.bb[WK];
        self.black_occ = self.bb[BP] | self.bb[BN] | self.bb[BB] | self.bb[BR] | self.bb[BQ] | self.bb[BK];
        self.all_occ = self.white_occ | self.black_occ;
    }

    #[inline]
    fn piece_at(&self, sq: u32) -> Option<usize> {
        let bit = 1u64 << sq;
        if (self.all_occ & bit) == 0 {
            return None;
        }
        let start = if (self.white_occ & bit) != 0 { 0 } else { 6 };
        for i in start..(start + 6) {
            if (self.bb[i] & bit) != 0 {
                return Some(i);
            }
        }
        None
    }

    #[inline]
    fn knight_attacks(sq: u32) -> u64 {
        let bit = 1u64 << sq;
        let l1 = (bit >> 1) & NOT_FILE_H;
        let l2 = (bit >> 2) & NOT_FILE_GH;
        let r1 = (bit << 1) & NOT_FILE_A;
        let r2 = (bit << 2) & NOT_FILE_AB;
        let h1 = l1 | r1;
        let h2 = l2 | r2;
        (h1 << 16) | (h1 >> 16) | (h2 << 8) | (h2 >> 8)
    }

    #[inline]
    fn king_attacks(sq: u32) -> u64 {
        let bit = 1u64 << sq;
        let mut atk = ((bit << 1) & NOT_FILE_A) | ((bit >> 1) & NOT_FILE_H);
        let row = bit | atk;
        atk |= (row << 8) | (row >> 8);
        atk
    }

    #[inline]
    fn ray_attacks(sq: u32, occ: u64, dr: i32, df: i32) -> u64 {
        let mut r = (sq / 8) as i32 + dr;
        let mut f = (sq % 8) as i32 + df;
        let mut atk = 0u64;
        while (0..8).contains(&r) && (0..8).contains(&f) {
            let bit = 1u64 << ((r * 8 + f) as u32);
            atk |= bit;
            if (occ & bit) != 0 {
                break;
            }
            r += dr;
            f += df;
        }
        atk
    }

    #[inline]
    fn bishop_attacks(sq: u32, occ: u64) -> u64 {
        Self::ray_attacks(sq, occ, 1, 1)
            | Self::ray_attacks(sq, occ, 1, -1)
            | Self::ray_attacks(sq, occ, -1, 1)
            | Self::ray_attacks(sq, occ, -1, -1)
    }

    #[inline]
    fn rook_attacks(sq: u32, occ: u64) -> u64 {
        Self::ray_attacks(sq, occ, 1, 0)
            | Self::ray_attacks(sq, occ, -1, 0)
            | Self::ray_attacks(sq, occ, 0, 1)
            | Self::ray_attacks(sq, occ, 0, -1)
    }

    #[inline]
    fn attackers_to_with_occ(&self, sq: u32, by_white: bool, occ: u64) -> u64 {
        if sq >= 64 {
            return 0;
        }
        let bit = 1u64 << sq;
        let (p, n, b, r, q, k) = if by_white {
            (self.bb[WP], self.bb[WN], self.bb[WB], self.bb[WR], self.bb[WQ], self.bb[WK])
        } else {
            (self.bb[BP], self.bb[BN], self.bb[BB], self.bb[BR], self.bb[BQ], self.bb[BK])
        };

        let pawn_sources = if by_white {
            ((bit >> 7) & NOT_FILE_A) | ((bit >> 9) & NOT_FILE_H)
        } else {
            ((bit << 7) & NOT_FILE_H) | ((bit << 9) & NOT_FILE_A)
        };

        let mut attackers = pawn_sources & p;
        attackers |= Self::knight_attacks(sq) & n;
        attackers |= Self::king_attacks(sq) & k;
        attackers |= Self::bishop_attacks(sq, occ) & (b | q);
        attackers |= Self::rook_attacks(sq, occ) & (r | q);
        attackers & occ
    }

    #[inline]
    fn attackers_to(&self, sq: u32, by_white: bool) -> u64 {
        self.attackers_to_with_occ(sq, by_white, self.all_occ)
    }

    #[inline]
    fn is_in_check(&self, white_king: bool) -> bool {
        let king_bb = if white_king { self.bb[WK] } else { self.bb[BK] };
        if king_bb == 0 {
            return false;
        }
        let ksq = king_bb.trailing_zeros();
        self.attackers_to(ksq, !white_king) != 0
    }

    fn make_move(&self, mv: Move16) -> Option<Board64> {
        let from_sq = mv.from as u32;
        let to_sq = mv.to as u32;
        let from_bit = 1u64 << from_sq;
        let to_bit = 1u64 << to_sq;

        let moving = self.piece_at(from_sq)?;
        let is_white = moving < 6;
        if is_white != self.white_to_move {
            return None;
        }

        let mut next = *self;
        next.ep_sq = -1;

        // Remove captured piece on destination square (if any)
        let opp_start = if is_white { 6 } else { 0 };
        for i in opp_start..(opp_start + 6) {
            next.bb[i] &= !to_bit;
        }

        // Move piece
        next.bb[moving] &= !from_bit;
        let placed = if mv.promo != 0 && (moving == WP || moving == BP) {
            let base = if is_white { 0 } else { 6 };
            match mv.promo {
                1 => base + WN,
                2 => base + WB,
                3 => base + WR,
                _ => base + WQ,
            }
        } else {
            moving
        };
        next.bb[placed] |= to_bit;

        // En-passant capture & double pawn push
        if moving == WP {
            if self.ep_sq >= 0 && to_sq == self.ep_sq as u32 {
                next.bb[BP] &= !(1u64 << (to_sq - 8));
            } else if to_sq == from_sq + 16 {
                next.ep_sq = (from_sq + 8) as i8;
            }
        } else if moving == BP {
            if self.ep_sq >= 0 && to_sq == self.ep_sq as u32 {
                next.bb[WP] &= !(1u64 << (to_sq + 8));
            } else if from_sq == to_sq + 16 {
                next.ep_sq = (to_sq + 8) as i8;
            }
        }

        // Castling rook move
        if moving == WK {
            next.castling &= !(CASTLE_WK | CASTLE_WQ);
            if from_sq == 4 && to_sq == 6 {
                next.bb[WR] &= !(1u64 << 7);
                next.bb[WR] |= 1u64 << 5;
            } else if from_sq == 4 && to_sq == 2 {
                next.bb[WR] &= !(1u64 << 0);
                next.bb[WR] |= 1u64 << 3;
            }
        } else if moving == BK {
            next.castling &= !(CASTLE_BK | CASTLE_BQ);
            if from_sq == 60 && to_sq == 62 {
                next.bb[BR] &= !(1u64 << 63);
                next.bb[BR] |= 1u64 << 61;
            } else if from_sq == 60 && to_sq == 58 {
                next.bb[BR] &= !(1u64 << 56);
                next.bb[BR] |= 1u64 << 59;
            }
        }

        // Update castling rights when rooks move or are captured
        if from_sq == 0 || to_sq == 0 { next.castling &= !CASTLE_WQ; }
        if from_sq == 7 || to_sq == 7 { next.castling &= !CASTLE_WK; }
        if from_sq == 56 || to_sq == 56 { next.castling &= !CASTLE_BQ; }
        if from_sq == 63 || to_sq == 63 { next.castling &= !CASTLE_BK; }

        next.white_to_move = !is_white;
        next.refresh_occ();

        if next.is_in_check(is_white) {
            return None;
        }
        Some(next)
    }

    fn generate_pseudo_moves(&self, captures_only: bool, out: &mut Vec<Move16>) {
        out.clear();
        let us_white = self.white_to_move;
        let (us_occ, opp_occ) = if us_white {
            (self.white_occ, self.black_occ)
        } else {
            (self.black_occ, self.white_occ)
        };
        let empty = !self.all_occ;

        // 1. Pawns
        let pawns = if us_white { self.bb[WP] } else { self.bb[BP] };
        let mut pbb = pawns;
        while pbb != 0 {
            let sq = pbb.trailing_zeros();
            pbb &= pbb - 1;
            let r = sq / 8;
            let f = sq % 8;

            if us_white {
                if r >= 7 { continue; }
                // Captures
                if f > 0 {
                    let t = sq + 7;
                    let tbit = 1u64 << t;
                    if (opp_occ & tbit) != 0 || self.ep_sq == t as i8 {
                        if r == 6 {
                            for pr in [4, 1, 3, 2] {
                                out.push(Move16 { from: sq as u8, to: t as u8, promo: pr });
                            }
                        } else {
                            out.push(Move16 { from: sq as u8, to: t as u8, promo: 0 });
                        }
                    }
                }
                if f < 7 {
                    let t = sq + 9;
                    let tbit = 1u64 << t;
                    if (opp_occ & tbit) != 0 || self.ep_sq == t as i8 {
                        if r == 6 {
                            for pr in [4, 1, 3, 2] {
                                out.push(Move16 { from: sq as u8, to: t as u8, promo: pr });
                            }
                        } else {
                            out.push(Move16 { from: sq as u8, to: t as u8, promo: 0 });
                        }
                    }
                }
                // Quiet pushes (promotions included even in captures_only)
                let t1 = sq + 8;
                if (empty & (1u64 << t1)) != 0 {
                    if r == 6 {
                        for pr in [4, 1, 3, 2] {
                            out.push(Move16 { from: sq as u8, to: t1 as u8, promo: pr });
                        }
                    } else if !captures_only {
                        out.push(Move16 { from: sq as u8, to: t1 as u8, promo: 0 });
                        if r == 1 {
                            let t2 = sq + 16;
                            if (empty & (1u64 << t2)) != 0 {
                                out.push(Move16 { from: sq as u8, to: t2 as u8, promo: 0 });
                            }
                        }
                    }
                }
            } else {
                if r == 0 { continue; }
                if f > 0 {
                    let t = sq - 9;
                    let tbit = 1u64 << t;
                    if (opp_occ & tbit) != 0 || self.ep_sq == t as i8 {
                        if r == 1 {
                            for pr in [4, 1, 3, 2] {
                                out.push(Move16 { from: sq as u8, to: t as u8, promo: pr });
                            }
                        } else {
                            out.push(Move16 { from: sq as u8, to: t as u8, promo: 0 });
                        }
                    }
                }
                if f < 7 {
                    let t = sq - 7;
                    let tbit = 1u64 << t;
                    if (opp_occ & tbit) != 0 || self.ep_sq == t as i8 {
                        if r == 1 {
                            for pr in [4, 1, 3, 2] {
                                out.push(Move16 { from: sq as u8, to: t as u8, promo: pr });
                            }
                        } else {
                            out.push(Move16 { from: sq as u8, to: t as u8, promo: 0 });
                        }
                    }
                }
                let t1 = sq - 8;
                if (empty & (1u64 << t1)) != 0 {
                    if r == 1 {
                        for pr in [4, 1, 3, 2] {
                            out.push(Move16 { from: sq as u8, to: t1 as u8, promo: pr });
                        }
                    } else if !captures_only {
                        out.push(Move16 { from: sq as u8, to: t1 as u8, promo: 0 });
                        if r == 6 {
                            let t2 = sq - 16;
                            if (empty & (1u64 << t2)) != 0 {
                                out.push(Move16 { from: sq as u8, to: t2 as u8, promo: 0 });
                            }
                        }
                    }
                }
            }
        }

        let target_mask = if captures_only { opp_occ } else { !us_occ };
        let base = if us_white { 0 } else { 6 };

        // 2. Knights
        let mut nbb = self.bb[base + WN];
        while nbb != 0 {
            let sq = nbb.trailing_zeros();
            nbb &= nbb - 1;
            let mut atk = Self::knight_attacks(sq) & target_mask;
            while atk != 0 {
                let t = atk.trailing_zeros();
                atk &= atk - 1;
                out.push(Move16 { from: sq as u8, to: t as u8, promo: 0 });
            }
        }

        // 3. Bishops + Queens (diagonal)
        let mut bbb = self.bb[base + WB] | self.bb[base + WQ];
        while bbb != 0 {
            let sq = bbb.trailing_zeros();
            bbb &= bbb - 1;
            let mut atk = Self::bishop_attacks(sq, self.all_occ) & target_mask;
            while atk != 0 {
                let t = atk.trailing_zeros();
                atk &= atk - 1;
                out.push(Move16 { from: sq as u8, to: t as u8, promo: 0 });
            }
        }

        // 4. Rooks + Queens (orthogonal)
        let mut rbb = self.bb[base + WR] | self.bb[base + WQ];
        while rbb != 0 {
            let sq = rbb.trailing_zeros();
            rbb &= rbb - 1;
            let mut atk = Self::rook_attacks(sq, self.all_occ) & target_mask;
            while atk != 0 {
                let t = atk.trailing_zeros();
                atk &= atk - 1;
                out.push(Move16 { from: sq as u8, to: t as u8, promo: 0 });
            }
        }

        // 5. King + Castling
        let kbb = self.bb[base + WK];
        if kbb != 0 {
            let ksq = kbb.trailing_zeros();
            let mut atk = Self::king_attacks(ksq) & target_mask;
            while atk != 0 {
                let t = atk.trailing_zeros();
                atk &= atk - 1;
                out.push(Move16 { from: ksq as u8, to: t as u8, promo: 0 });
            }
            if !captures_only && !self.is_in_check(us_white) {
                if us_white && ksq == 4 {
                    if (self.castling & CASTLE_WK) != 0
                        && (self.all_occ & ((1u64 << 5) | (1u64 << 6))) == 0
                        && self.attackers_to(5, false) == 0
                        && self.attackers_to(6, false) == 0
                    {
                        out.push(Move16 { from: 4, to: 6, promo: 0 });
                    }
                    if (self.castling & CASTLE_WQ) != 0
                        && (self.all_occ & ((1u64 << 1) | (1u64 << 2) | (1u64 << 3))) == 0
                        && self.attackers_to(3, false) == 0
                        && self.attackers_to(2, false) == 0
                    {
                        out.push(Move16 { from: 4, to: 2, promo: 0 });
                    }
                } else if !us_white && ksq == 60 {
                    if (self.castling & CASTLE_BK) != 0
                        && (self.all_occ & ((1u64 << 61) | (1u64 << 62))) == 0
                        && self.attackers_to(61, true) == 0
                        && self.attackers_to(62, true) == 0
                    {
                        out.push(Move16 { from: 60, to: 62, promo: 0 });
                    }
                    if (self.castling & CASTLE_BQ) != 0
                        && (self.all_occ & ((1u64 << 57) | (1u64 << 58) | (1u64 << 59))) == 0
                        && self.attackers_to(59, true) == 0
                        && self.attackers_to(58, true) == 0
                    {
                        out.push(Move16 { from: 60, to: 58, promo: 0 });
                    }
                }
            }
        }
    }

    fn has_any_legal_move(&self) -> bool {
        let mut buf = Vec::with_capacity(48);
        self.generate_pseudo_moves(false, &mut buf);
        for mv in buf {
            if self.make_move(mv).is_some() {
                return true;
            }
        }
        false
    }

    /// True if side-to-move has an immediate checkmate-in-1.
    fn has_mate_in_1(&self) -> bool {
        let mut buf = Vec::with_capacity(48);
        self.generate_pseudo_moves(false, &mut buf);
        for mv in buf {
            if let Some(after) = self.make_move(mv) {
                if after.is_in_check(after.white_to_move) && !after.has_any_legal_move() {
                    return true;
                }
            }
        }
        false
    }

    /// Static Exchange Evaluation (SEE) in pawns on `sq` when `attacker_white` captures first.
    fn see_pawns(&self, sq: u32, attacker_white: bool) -> i32 {
        let target_piece = match self.piece_at(sq) {
            Some(p) => p,
            None => return 0,
        };
        let target_is_white = target_piece < 6;
        if target_is_white == attacker_white {
            return 0;
        }
        let target_type = target_piece % 6;
        if target_type == 5 {
            return 0;
        }

        let mut occ = self.all_occ;
        let mut gain = [0i32; 32];
        let mut d = 0usize;
        gain[0] = PIECE_VALUES_PAWNS[target_type];

        let mut side_white = attacker_white;
        let mut current_victim_val = PIECE_VALUES_PAWNS[target_type];

        loop {
            let attackers = self.attackers_to_with_occ(sq, side_white, occ);
            if attackers == 0 {
                break;
            }
            // Pick least valuable attacker
            let base = if side_white { 0 } else { 6 };
            let mut chosen_sq: Option<u32> = None;
            let mut chosen_type: usize = 5;
            for pt in 0..6 {
                let subset = attackers & self.bb[base + pt];
                if subset != 0 {
                    chosen_sq = Some(subset.trailing_zeros());
                    chosen_type = pt;
                    break;
                }
            }
            let lva_sq = match chosen_sq {
                Some(s) => s,
                None => break,
            };
            occ &= !(1u64 << lva_sq);
            d += 1;
            if d >= 31 {
                break;
            }
            gain[d] = current_victim_val - gain[d - 1];
            if (-gain[d - 1]).max(gain[d]) < 0 {
                break;
            }
            current_victim_val = PIECE_VALUES_PAWNS[chosen_type];
            side_white = !side_white;
        }

        while d > 1 {
            d -= 1;
            gain[d - 1] = -((-gain[d - 1]).max(gain[d]));
        }
        if d == 0 {
            return 0;
        }
        gain[0].max(0)
    }

    /// Packed tactical scan: [hangingCount, (sq | (gain << 8))..., dangerCount, (sq | (loss << 8))...]
    fn scan_tactics_packed(&self, viewer_white: bool) -> Vec<i32> {
        let mut hanging: Vec<(i32, u32)> = Vec::with_capacity(8);
        let mut danger: Vec<(i32, u32)> = Vec::with_capacity(8);

        let opp_occ = if viewer_white { self.black_occ } else { self.white_occ };
        let us_occ = if viewer_white { self.white_occ } else { self.black_occ };
        let opp_king = if viewer_white { self.bb[BK] } else { self.bb[WK] };
        let us_king = if viewer_white { self.bb[WK] } else { self.bb[BK] };

        let mut m = opp_occ & !opp_king;
        while m != 0 {
            let sq = m.trailing_zeros();
            m &= m - 1;
            let gain = self.see_pawns(sq, viewer_white);
            if gain >= 1 {
                hanging.push((gain, sq));
            }
        }
        hanging.sort_unstable_by(|a, b| b.0.cmp(&a.0));

        let mut f = us_occ & !us_king;
        while f != 0 {
            let sq = f.trailing_zeros();
            f &= f - 1;
            let loss = self.see_pawns(sq, !viewer_white);
            if loss >= 1 {
                danger.push((loss, sq));
            }
        }
        danger.sort_unstable_by(|a, b| b.0.cmp(&a.0));

        let mut out = Vec::with_capacity(2 + hanging.len() + danger.len());
        out.push(hanging.len() as i32);
        for (g, sq) in hanging {
            out.push(((g.clamp(1, 20) << 8) | (sq as i32 & 0xFF)) as i32);
        }
        out.push(danger.len() as i32);
        for (l, sq) in danger {
            out.push(((l.clamp(1, 20) << 8) | (sq as i32 & 0xFF)) as i32);
        }
        out
    }

    /// Fast zero-GC bitboard material + center/mobility heuristic in centipawns (White perspective).
    fn eval_fast_cp(&self) -> i32 {
        let mut score: i32 = 0;
        for pt in 0..5 {
            score += (self.bb[pt].count_ones() as i32 - self.bb[pt + 6].count_ones() as i32) * PIECE_VALUES_CP[pt];
        }

        // Bishop pair bonus
        if self.bb[WB].count_ones() >= 2 { score += 30; }
        if self.bb[BB].count_ones() >= 2 { score -= 30; }

        // Center control bonus (d4, e4, d5, e5)
        const CENTER4: u64 = (1u64 << 27) | (1u64 << 28) | (1u64 << 35) | (1u64 << 36);
        score += ((self.white_occ & CENTER4).count_ones() as i32) * 14;
        score -= ((self.black_occ & CENTER4).count_ones() as i32) * 14;

        // Pawn advancement bonus
        let mut wp = self.bb[WP];
        while wp != 0 {
            let sq = wp.trailing_zeros();
            wp &= wp - 1;
            score += ((sq / 8) as i32 - 1).max(0) * 6;
        }
        let mut bp = self.bb[BP];
        while bp != 0 {
            let sq = bp.trailing_zeros();
            bp &= bp - 1;
            score -= (6 - (sq / 8) as i32).max(0) * 6;
        }

        score += if self.white_to_move { 10 } else { -10 };
        score
    }

    #[inline]
    fn eval_stm_cp(&self) -> i32 {
        let w = self.eval_fast_cp();
        if self.white_to_move { w } else { -w }
    }
}

struct SearchCtx {
    nodes: u32,
    max_nodes: u32,
}

impl SearchCtx {
    fn quiescence(&mut self, board: &Board64, mut alpha: i32, beta: i32, qply: i32) -> i32 {
        self.nodes = self.nodes.saturating_add(1);
        let stand_pat = board.eval_stm_cp();
        if stand_pat >= beta || qply >= 6 || self.nodes >= self.max_nodes {
            return stand_pat;
        }
        if stand_pat > alpha {
            alpha = stand_pat;
        }
        let mut moves = Vec::with_capacity(24);
        board.generate_pseudo_moves(true, &mut moves);
        moves.sort_unstable_by_key(|m| {
            let victim = board.piece_at(m.to as u32).map(|p| PIECE_VALUES_CP[p % 6]).unwrap_or(0);
            let attacker = board.piece_at(m.from as u32).map(|p| PIECE_VALUES_CP[p % 6]).unwrap_or(100);
            -(victim * 10 - attacker)
        });
        for mv in moves {
            if let Some(child) = board.make_move(mv) {
                let score = -self.quiescence(&child, -beta, -alpha, qply + 1);
                if score >= beta {
                    return beta;
                }
                if score > alpha {
                    alpha = score;
                }
            }
        }
        alpha
    }

    fn negamax(&mut self, board: &Board64, depth: i32, mut alpha: i32, beta: i32, ply: i32) -> (i32, Option<Move16>) {
        self.nodes = self.nodes.saturating_add(1);
        if depth <= 0 || self.nodes >= self.max_nodes {
            return (self.quiescence(board, alpha, beta, 0), None);
        }
        let mut moves = Vec::with_capacity(48);
        board.generate_pseudo_moves(false, &mut moves);
        moves.sort_unstable_by_key(|m| {
            let cap = board.piece_at(m.to as u32).map(|p| PIECE_VALUES_CP[p % 6]).unwrap_or(0);
            let promo_bonus = if m.promo == 4 { 800 } else if m.promo != 0 { 300 } else { 0 };
            -(cap + promo_bonus)
        });

        let mut best_score = -MATE_SCORE - 100;
        let mut best_move: Option<Move16> = None;
        let mut legal_count = 0;

        for mv in moves {
            if let Some(child) = board.make_move(mv) {
                legal_count += 1;
                let (child_score, _) = self.negamax(&child, depth - 1, -beta, -alpha, ply + 1);
                let score = -child_score;
                if score > best_score {
                    best_score = score;
                    best_move = Some(mv);
                }
                if score > alpha {
                    alpha = score;
                }
                if alpha >= beta {
                    break;
                }
            }
        }

        if legal_count == 0 {
            if board.is_in_check(board.white_to_move) {
                return (-MATE_SCORE + ply, None);
            }
            return (0, None);
        }
        (best_score, best_move)
    }
}

fn check_candidates_mate_in_1_mask(fen: &str, uci_csv: &str) -> i32 {
    let board = match Board64::from_fen(fen) {
        Some(b) => b,
        None => return 0,
    };
    let mut mask: i32 = 0;
    for (idx, tok) in uci_csv.split(',').take(30).enumerate() {
        if let Some(mv) = Move16::from_uci(tok) {
            if let Some(after) = board.make_move(mv) {
                // If our move itself checkmates opponent, it does NOT allow opponent mate-in-1
                if after.is_in_check(after.white_to_move) && !after.has_any_legal_move() {
                    continue;
                }
                if after.has_mate_in_1() {
                    mask |= 1 << idx;
                }
            }
        }
    }
    mask
}

fn encode_maia_tokens_vec(fens_joined: &str, channels: usize, active_is_white: bool, mirror_for_black: bool) -> Vec<f32> {
    let mut out = vec![0.0f32; 64 * channels];
    let num_frames = (channels / 12).max(1);
    let raw_fens: Vec<&str> = fens_joined.split('|').filter(|s| !s.is_empty()).collect();
    if raw_fens.is_empty() {
        return out;
    }
    let boards: Vec<Board64> = raw_fens.iter().filter_map(|f| Board64::from_fen(f)).collect();
    if boards.is_empty() {
        return out;
    }
    let recent_start = boards.len().saturating_sub(num_frames);
    let recent = &boards[recent_start..];
    let pad_count = num_frames.saturating_sub(recent.len());

    for frame_idx in 0..num_frames {
        let frame_board = if frame_idx < pad_count {
            &recent[0]
        } else {
            &recent[frame_idx - pad_count]
        };
        let channel_base = frame_idx * 12;
        for sq_idx in 0..64usize {
            let src_sq = if mirror_for_black {
                let r = sq_idx / 8;
                let f = sq_idx % 8;
                (7 - r) * 8 + f
            } else {
                sq_idx
            };
            if let Some(piece) = frame_board.piece_at(src_sq as u32) {
                let is_white = piece < 6;
                let pt = piece % 6;
                let plane = if is_white == active_is_white { pt } else { pt + 6 };
                out[sq_idx * channels + channel_base + plane] = 1.0f32;
            }
        }
    }
    out
}

#[no_mangle]
pub extern "system" fn Java_com_maiavision_chess_NativeRustCoreBridge_nativeVersion(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    env.new_string("maia-rust-bitboard-2.0")
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_maiavision_chess_NativeRustCoreBridge_nativeEvalFenFastCp(
    mut env: JNIEnv,
    _class: JClass,
    fen: JString,
) -> jint {
    let fen_str: String = match env.get_string(&fen) {
        Ok(s) => s.into(),
        Err(_) => return 0,
    };
    Board64::from_fen(&fen_str).map(|b| b.eval_fast_cp()).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_com_maiavision_chess_NativeRustCoreBridge_nativeCheckCandidatesMateIn1(
    mut env: JNIEnv,
    _class: JClass,
    fen: JString,
    uci_moves_csv: JString,
) -> jint {
    let fen_str: String = match env.get_string(&fen) {
        Ok(s) => s.into(),
        Err(_) => return 0,
    };
    let csv_str: String = match env.get_string(&uci_moves_csv) {
        Ok(s) => s.into(),
        Err(_) => return 0,
    };
    check_candidates_mate_in_1_mask(&fen_str, &csv_str)
}

#[no_mangle]
pub extern "system" fn Java_com_maiavision_chess_NativeRustCoreBridge_nativeScanTactics(
    mut env: JNIEnv,
    _class: JClass,
    fen: JString,
    viewer_is_white: jboolean,
) -> jintArray {
    let fen_str: String = match env.get_string(&fen) {
        Ok(s) => s.into(),
        Err(_) => return std::ptr::null_mut(),
    };
    let packed = match Board64::from_fen(&fen_str) {
        Some(b) => b.scan_tactics_packed(viewer_is_white != JNI_FALSE),
        None => return std::ptr::null_mut(),
    };
    match env.new_int_array(packed.len() as i32) {
        Ok(arr) => {
            if env.set_int_array_region(&arr, 0, &packed).is_ok() {
                arr.into_raw()
            } else {
                std::ptr::null_mut()
            }
        }
        Err(_) => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_maiavision_chess_NativeRustCoreBridge_nativeEvalPositionSearch(
    mut env: JNIEnv,
    _class: JClass,
    fen: JString,
    depth: jint,
    max_nodes: jint,
) -> jlong {
    let fen_str: String = match env.get_string(&fen) {
        Ok(s) => s.into(),
        Err(_) => return 0,
    };
    let board = match Board64::from_fen(&fen_str) {
        Some(b) => b,
        None => return 0,
    };
    let safe_depth = depth.clamp(1, 5);
    let safe_nodes = max_nodes.clamp(256, 80_000) as u32;
    let mut ctx = SearchCtx { nodes: 0, max_nodes: safe_nodes };
    let (stm_score, best_mv) = ctx.negamax(&board, safe_depth, -MATE_SCORE - 50, MATE_SCORE + 50, 0);
    let white_score = if board.white_to_move { stm_score } else { -stm_score };
    let packed_mv = best_mv.map(|m| m.pack()).unwrap_or(0);
    ((white_score as i64) << 32) | (packed_mv as i64 & 0xFFFF_FFFF)
}

#[no_mangle]
pub extern "system" fn Java_com_maiavision_chess_NativeRustCoreBridge_nativeEncodeMaiaTokens(
    mut env: JNIEnv,
    _class: JClass,
    fens_joined: JString,
    channels: jint,
    active_is_white: jboolean,
    mirror_for_black: jboolean,
) -> jfloatArray {
    if channels <= 0 || channels > 256 {
        return std::ptr::null_mut();
    }
    let joined: String = match env.get_string(&fens_joined) {
        Ok(s) => s.into(),
        Err(_) => return std::ptr::null_mut(),
    };
    let data = encode_maia_tokens_vec(
        &joined,
        channels as usize,
        active_is_white != JNI_FALSE,
        mirror_for_black != JNI_FALSE,
    );
    match env.new_float_array(data.len() as i32) {
        Ok(arr) => {
            if env.set_float_array_region(&arr, 0, &data).is_ok() {
                arr.into_raw()
            } else {
                std::ptr::null_mut()
            }
        }
        Err(_) => std::ptr::null_mut(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn startpos_eval_and_legal_moves() {
        let b = Board64::from_fen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
            .expect("valid startpos");
        assert_eq!(b.eval_fast_cp(), 10);
        let mut moves = Vec::new();
        b.generate_pseudo_moves(false, &mut moves);
        let legal = moves.into_iter().filter(|&m| b.make_move(m).is_some()).count();
        assert_eq!(legal, 20);
    }

    #[test]
    fn fools_mate_candidate_detected_in_batch_mask() {
        // After 1. f3 e5, g2g4 allows 2... Qh4# while d2d3 does not
        let fen = "rnbqkbnr/pppp1ppp/8/4p3/8/5P2/PPPPP1PP/RNBQKBNR w KQkq - 0 2";
        let mask = check_candidates_mate_in_1_mask(fen, "d2d3,g2g4,e2e4");
        assert_eq!(mask & 1, 0); // d2d3 safe
        assert_ne!(mask & 2, 0); // g2g4 allows Qh4#
        assert_eq!(mask & 4, 0); // e2e4 safe
    }

    #[test]
    fn scan_tactics_detects_hanging_queen() {
        // Black queen on d5 undefended, white knight on c3 can capture it
        let fen = "4k3/8/8/3q4/8/2N5/8/4K3 w - - 0 1";
        let b = Board64::from_fen(fen).expect("valid fen");
        let packed = b.scan_tactics_packed(true);
        assert_eq!(packed[0], 1); // 1 hanging opponent piece
        let entry = packed[1];
        let sq = entry & 0xFF;
        let gain = entry >> 8;
        assert_eq!(sq, 4 * 8 + 3); // d5
        assert_eq!(gain, 9); // Queen = 9 pawns
    }

    #[test]
    fn search_finds_mate_in_1() {
        let fen = "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1";
        let b = Board64::from_fen(fen).expect("valid fen");
        let mut ctx = SearchCtx { nodes: 0, max_nodes: 20_000 };
        let (score, best) = ctx.negamax(&b, 2, -MATE_SCORE - 50, MATE_SCORE + 50, 0);
        assert!(score > MATE_SCORE - 10);
        let mv = best.expect("best move");
        assert_eq!(mv.from, 3); // d1
        assert_eq!(mv.to, 59); // d8
    }

    #[test]
    fn maia_token_encoder_matches_expected_planes() {
        let fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
        let data = encode_maia_tokens_vec(fen, 12, true, false);
        assert_eq!(data.len(), 64 * 12);
        // White rook on a1 (sq=0) -> plane 3
        assert_eq!(data[0 * 12 + 3], 1.0f32);
        // Black king on e8 (sq=60) -> plane 11
        assert_eq!(data[60 * 12 + 11], 1.0f32);
    }
}
