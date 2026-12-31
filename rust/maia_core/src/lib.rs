use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jint, jstring, JNI_FALSE, JNI_TRUE};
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

#[derive(Clone, Copy, Default)]
struct Board64 {
    bb: [u64; 12],
    white_occ: u64,
    black_occ: u64,
    all_occ: u64,
    white_to_move: bool,
}

impl Board64 {
    fn from_fen(fen: &str) -> Option<Self> {
        let mut parts = fen.split_whitespace();
        let placement = parts.next()?;
        let stm = parts.next().unwrap_or("w");
        let mut b = Board64 {
            white_to_move: stm == "w",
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
        b.white_occ = b.bb[WP] | b.bb[WN] | b.bb[WB] | b.bb[WR] | b.bb[WQ] | b.bb[WK];
        b.black_occ = b.bb[BP] | b.bb[BN] | b.bb[BB] | b.bb[BR] | b.bb[BQ] | b.bb[BK];
        b.all_occ = b.white_occ | b.black_occ;
        Some(b)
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

    fn attackers_to(&self, sq: u32, by_white: bool) -> u64 {
        if sq >= 64 {
            return 0;
        }
        let bit = 1u64 << sq;
        let (p, n, b, r, q, k) = if by_white {
            (self.bb[WP], self.bb[WN], self.bb[WB], self.bb[WR], self.bb[WQ], self.bb[WK])
        } else {
            (self.bb[BP], self.bb[BN], self.bb[BB], self.bb[BR], self.bb[BQ], self.bb[BK])
        };

        // Pawns that attack `sq`
        let pawn_sources = if by_white {
            ((bit >> 7) & NOT_FILE_A) | ((bit >> 9) & NOT_FILE_H)
        } else {
            ((bit << 7) & NOT_FILE_H) | ((bit << 9) & NOT_FILE_A)
        };

        let mut attackers = pawn_sources & p;
        attackers |= Self::knight_attacks(sq) & n;
        attackers |= Self::king_attacks(sq) & k;
        attackers |= Self::bishop_attacks(sq, self.all_occ) & (b | q);
        attackers |= Self::rook_attacks(sq, self.all_occ) & (r | q);
        attackers
    }

    /// Fast zero-GC bitboard material + center/mobility heuristic in centipawns (White perspective).
    /// Used for ultra-fast tactical pre-screening; Stockfish UCI remains the sole source for Game Review accuracy.
    fn eval_fast_cp(&self) -> i32 {
        let mut score: i32 = 0;
        score += (self.bb[WP].count_ones() as i32 - self.bb[BP].count_ones() as i32) * 100;
        score += (self.bb[WN].count_ones() as i32 - self.bb[BN].count_ones() as i32) * 320;
        score += (self.bb[WB].count_ones() as i32 - self.bb[BB].count_ones() as i32) * 330;
        score += (self.bb[WR].count_ones() as i32 - self.bb[BR].count_ones() as i32) * 500;
        score += (self.bb[WQ].count_ones() as i32 - self.bb[BQ].count_ones() as i32) * 900;

        // Bishop pair bonus
        if self.bb[WB].count_ones() >= 2 {
            score += 30;
        }
        if self.bb[BB].count_ones() >= 2 {
            score -= 30;
        }

        // Center control bonus (d4, e4, d5, e5)
        const CENTER4: u64 = (1u64 << 27) | (1u64 << 28) | (1u64 << 35) | (1u64 << 36);
        score += ((self.white_occ & CENTER4).count_ones() as i32) * 14;
        score -= ((self.black_occ & CENTER4).count_ones() as i32) * 14;

        // Tempo bonus
        score += if self.white_to_move { 10 } else { -10 };
        score
    }
}

#[no_mangle]
pub extern "system" fn Java_com_maiavision_chess_NativeRustCoreBridge_nativeVersion(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    env.new_string("maia-rust-bitboard-1.0")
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
pub extern "system" fn Java_com_maiavision_chess_NativeRustCoreBridge_nativeIsSquareAttacked(
    mut env: JNIEnv,
    _class: JClass,
    fen: JString,
    sq_index: jint,
    by_white: jboolean,
) -> jboolean {
    if !(0..64).contains(&sq_index) {
        return JNI_FALSE;
    }
    let fen_str: String = match env.get_string(&fen) {
        Ok(s) => s.into(),
        Err(_) => return JNI_FALSE,
    };
    let attacked = Board64::from_fen(&fen_str)
        .map(|b| b.attackers_to(sq_index as u32, by_white != JNI_FALSE) != 0)
        .unwrap_or(false);
    if attacked { JNI_TRUE } else { JNI_FALSE }
}

#[no_mangle]
pub extern "system" fn Java_com_maiavision_chess_NativeRustCoreBridge_nativeCountAttackers(
    mut env: JNIEnv,
    _class: JClass,
    fen: JString,
    sq_index: jint,
    by_white: jboolean,
) -> jint {
    if !(0..64).contains(&sq_index) {
        return 0;
    }
    let fen_str: String = match env.get_string(&fen) {
        Ok(s) => s.into(),
        Err(_) => return 0,
    };
    Board64::from_fen(&fen_str)
        .map(|b| b.attackers_to(sq_index as u32, by_white != JNI_FALSE).count_ones() as jint)
        .unwrap_or(0)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn startpos_eval_and_attacks() {
        let b = Board64::from_fen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
            .expect("valid startpos");
        assert_eq!(b.eval_fast_cp(), 10); // symmetric + white tempo
        // e3 (sq = 2*8 + 4 = 20) is attacked by d2 & f2 pawns (2 white attackers)
        assert_eq!(b.attackers_to(20, true).count_ones(), 2);
        // e5 (sq = 4*8 + 4 = 36) has 0 white attackers in startpos
        assert_eq!(b.attackers_to(36, true).count_ones(), 0);
    }

    #[test]
    fn scholar_mate_queen_attack() {
        let b = Board64::from_fen("r1bqkb1r/pppp1Qpp/2n2n2/4p3/2B1P3/8/PPPP1PPP/RNB1K1NR b KQkq - 0 4")
            .expect("valid fen");
        // Black king on e8 (sq = 7*8 + 4 = 60) is attacked by white queen on f7
        assert!(b.attackers_to(60, true) != 0);
    }
}
