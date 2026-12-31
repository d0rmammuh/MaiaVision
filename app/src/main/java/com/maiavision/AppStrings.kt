package com.maiavision

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Shared composition-local Bengali/English language flag.
 * Provided once at the HUD root so every drawer, card, modal and pill re-renders immediately
 * when the user taps বাংলা / EN — without reloading the WebView or disturbing a live game.
 */
internal val LocalAppBn = staticCompositionLocalOf { false }

/**
 * Central bidirectional Bengali/English string catalogue + safe pattern translations.
 * Only strings explicitly present in [enToBn] or [bnSourceToEn] (or matching known templates)
 * are translated; dynamic values like opening names, SAN moves and model filenames pass through unchanged.
 */
internal object AppStrings {

    private val enToBn: Map<String, String> = mapOf(
        // Tabs & top bar
        "Bullet bot tempo: faster pacing & no slide animation (base delay unchanged)." to "বুলেট বট টেম্পো: দ্রুত ছন্দ ও অ্যানিমেশনবিহীন চাল (মূল ডিলে অপরিবর্তিত থাকে)।",
        "Higher % trusts natural Maia intuition; lower % lets Maia Value and 2-ply reply checks tip close moves." to "বেশি % স্বাভাবিক Maia সহজাত বোধে ভরসা করে; কম % Value ও ২-প্লাই জবাব যাচাইকে কাছাকাছি চালে ভারী করে।",
        "Bot Blunder Guard" to "বট ব্লান্ডার গার্ড",
        "Bot rejects flagged moves when a safe Maia alternative exists." to "নিরাপদ Maia বিকল্প থাকলে বট চিহ্নিত ভুল চাল বাদ দিয়ে নিরাপদ চাল বেছে নেয়।",
        "Maia Balanced" to "Maia ব্যালেন্সড",
        "Maia Human" to "Maia হিউম্যান",
        "Maia Value" to "Maia ভ্যালু",
        "My Side" to "আমার পক্ষ",
        "White Only" to "শুধু সাদা",
        "Black Only" to "শুধু কালো",
        "Bot vs Bot" to "বট বনাম বট",
        "Brilliant" to "ব্রিলিয়ান্ট",
        "Great" to "গ্রেট",
        "Best" to "সেরা",
        "Excellent" to "চমৎকার",
        "Good" to "ভালো",
        "Inaccuracy" to "ইনঅ্যাকুরেসি",
        "Mistake" to "ভুল",
        "Miss" to "মিস",
        "Blunder" to "ব্লান্ডার",
        "Mate in 1!" to "মেট ইন ১!",
        "Opening" to "ওপেনিং",
        "Middlegame" to "মিডলগেম",
        "Endgame" to "এন্ডগেম",
        "Accuracy" to "একুরেসি",
        "Play" to "খেলা",
        "Engine" to "ইঞ্জিন",
        "Bot" to "বট",
        "Display" to "ডিসপ্লে",
        "Back" to "পিছনে",
        "Close" to "বন্ধ",
        "Cancel" to "বাতিল",
        "Apply" to "বসান",
        "Save" to "সেভ",
        "Done" to "শেষ",
        "Delete" to "মুছুন",
        "Use" to "ব্যবহার",
        "Get" to "ডাউনলোড",
        "Import" to "ইমপোর্ট",
        "More" to "আরও",
        "Ready" to "প্রস্তুত",
        "No model" to "কোনো মডেল নেই",
        "ACTIVE" to "সক্রিয়",
        "White" to "সাদা",
        "Black" to "কালো",
        "Both" to "উভয়",
        "Off" to "বন্ধ",
        "Smart" to "স্মার্ট",
        "Manual" to "ম্যানুয়াল",
        "Auto" to "অটো",
        "Bullet" to "বুলেট",
        "Blitz" to "ব্লিৎজ",
        "Rapid" to "র‍্যাপিড",
        "Puzzle" to "পাজল",
        "Live" to "লাইভ",
        "On" to "চালু",
        "Checking..." to "চেক করা হচ্ছে...",

        // Drawer / sub-screen titles
        "Model Manager" to "মডেল ম্যানেজার",
        "Maia-3 ONNX Slots" to "Maia-3 ONNX স্লট",
        "Root Turbo" to "রুট টার্বো",
        "Performance Optimization" to "পারফরম্যান্স অপ্টিমাইজেশন",
        "Root Active" to "রুট সক্রিয়",
        "Root Unavailable" to "রুট নেই",
        "Unavailable" to "পাওয়া যায়নি",

        // Play tab
        "Ready for live move tracking" to "লাইভ চাল ট্র্যাকিংয়ের জন্য প্রস্তুত",
        "Game Setup" to "গেম সেটআপ",
        "Platform" to "প্ল্যাটফর্ম",
        "Speed Profile" to "স্পিড প্রোফাইল",
        "Site Sync Speed (Polling)" to "সাইট সিঙ্ক স্পিড (পোলিং)",
        "Turn Control" to "টার্ন নিয়ন্ত্রণ",
        "My Turn: ON" to "আমার পালা: চালু",
        "My Turn: OFF" to "আমার পালা: বন্ধ",
        "Turn: Auto" to "পালা: অটো",
        "Turn: White*" to "পালা: সাদা*",
        "Turn: Black*" to "পালা: কালো*",
        "Opponent" to "প্রতিপক্ষ",
        "Match opponent strength automatically" to "প্রতিপক্ষের রেটিং অনুযায়ী স্বয়ংক্রিয়ভাবে শক্তি মিলায়",
        "Review" to "রিভিউ",
        "Copy PGN" to "PGN কপি",
        "Full Board Arrows" to "ফুল বোর্ড অ্যারো",

        // Engine tab
        "Maia Neural Engine" to "Maia নিউরাল ইঞ্জিন",
        "ONLY ENGINE" to "একমাত্র ইঞ্জিন",
        "No Model" to "মডেল নেই",
        "Lookahead Presets" to "লুকঅ্যাহেড প্রিসেট",
        "Bullet Fast" to "বুলেট ফাস্ট",
        "Balanced" to "ব্যালেন্সড",
        "Deep Human" to "ডিপ হিউম্যান",
        "Lookahead Presets Info" to "প্রিসেট পরিচিতি",
        "Bullet Fast: 3 candidates, 78% Policy, faster replies.\nBalanced: 4 candidates, 70% Policy for everyday play.\nDeep Human: 5 candidates, 60% Policy for deeper Value lookahead. Applies without touching opponent ELO." to
            "বুলেট ফাস্ট: ৩ ক্যান্ডিডেট, ৭৮% পলিসি — দ্রুত উত্তর।\nব্যালেন্সড: ৪ ক্যান্ডিডেট, ৭০% পলিসি — নিয়মিত খেলার জন্য।\nডিপ হিউম্যান: ৫ ক্যান্ডিডেট, ৬০% পলিসি — গভীর ভ্যালু লুকঅ্যাহেড। প্রতিপক্ষের ELO বদলায় না।",
        "Maia Strength" to "Maia শক্তি",
        "Maia Primary ELO" to "Maia প্রাইমারি ELO",
        "Primary human playing strength and Maia Policy profile." to "মূল মানুষী শক্তি এবং Maia পলিসি প্রোফাইল।",
        "Maia Secondary ELO" to "Maia সেকেন্ডারি ELO",
        "Second Maia perspective used for diversity and consensus." to "বৈচিত্র্য ও কনসেনসাসের জন্য দ্বিতীয় Maia দৃষ্টিভঙ্গি।",
        "Human Lookahead Tuning" to "হিউম্যান লুকঅ্যাহেড টিউনিং",
        "Lookahead Candidates" to "লুকঅ্যাহেড ক্যান্ডিডেট",
        "2–3 candidates for faster replies; 4–5 checks more Maia options." to "২–৩ ক্যান্ডিডেট দ্রুত উত্তরের জন্য; ৪–৫ বেশি Maia বিকল্প যাচাই করে।",
        "Policy Intuition %" to "পলিসি অন্তর্দৃষ্টি %",
        "Higher % trusts natural Maia moves; lower % leans on Maia Value head." to "বেশি % স্বাভাবিক Maia চালে ভরসা করে; কম % Maia Value মূল্যায়নে বেশি ঝুঁকে।",
        "Maia Behaviour" to "Maia আচরণ",
        "Maia-3 Human Lookahead" to "Maia-3 হিউম্যান লুকঅ্যাহেড",
        "2-ply opponent-reply check before ranking (skips only under 20s scramble)" to "চাল সাজানোর আগে ২-প্লাই প্রতিপক্ষ-জবাব যাচাই (শুধু কম ঘড়িতে ছোট হয়)",
        "Maia Value Candidate Scoring" to "Maia Value ক্যান্ডিডেট স্কোরিং",
        "Value-head eval labels and win-probability scores per candidate" to "প্রতিটি ক্যান্ডিডেটের Value-head মূল্যায়ন ও জয়ের সম্ভাবনা দেখায়",
        "Tactical Blunder Shield (Board)" to "ট্যাকটিক্যাল ব্লান্ডার শিল্ড (বোর্ড)",
        "Tactical Blunder Shield" to "ট্যাকটিক্যাল ব্লান্ডার শিল্ড",
        "Board warning pills + flags weak Maia moves; does not force bot play" to "বোর্ডে সতর্কতা পিল ও দুর্বল Maia চাল চিহ্নিত করে; বটকে জোর করে চালায় না",
        "Maia Value-drop guard plus exact mate-in-1 and hanging-piece checks" to "Maia Value পতনের সুরক্ষা সাথে নির্ভুল মেট-ইন-১ ও হ্যাংয়িং পিস যাচাই",
        "performance tweaks on" to "টি পারফরম্যান্স টিউন সচল",
        "Models Installed" to "টি মডেল ইনস্টল করা",
        "active" to "সক্রিয়",

        // Bot tab
        "Bot is OFF" to "বট বন্ধ আছে",
        "Bot is paused" to "বট বিরতি দিয়েছে",
        "Bot is running" to "বট চলছে",
        "PAUSED" to "বিরতি",
        "READY" to "প্রস্তুত",
        "Clock" to "ঘড়ি",
        "Last move" to "শেষ চাল",
        "Stop Bot" to "বট বন্ধ করুন",
        "Start Bot" to "বট চালু করুন",
        "Start & Play" to "শুরু ও খেলুন",
        "Resume" to "আবার শুরু",
        "Pause" to "বিরতি",
        "Best Move Now" to "সেরা চাল দাও",
        "One-shot waits for complete, matching-position analysis and never sends a blind fallback." to
            "ওয়ান-শট চাল সম্পূর্ণ ও মিল থাকা পজিশনের বিশ্লেষণ অপেক্ষা করে; অন্ধ ফলব্যাক কখনো পাঠায় না।",
        "Best Move Now waits for complete analysis and never sends a blind fallback." to
            "Best Move Now সম্পূর্ণ বিশ্লেষণের অপেক্ষা করে এবং অন্ধ ফলব্যাক পাঠায় না।",
        "Playing Style" to "খেলার ধরন",
        "Engine Style" to "ইঞ্জিন স্টাইল",
        "Human" to "হিউম্যান",
        "Value" to "ভ্যালু",
        "Bot Play Mode" to "বট চালানোর মোড",
        "Bullet Turbo Mode" to "বুলেট টার্বো মোড",
        "Bullet Turbo" to "বুলেট টার্বো",
        "Base Move Delay" to "মূল চাল-বিরতি",
        "Scales down automatically on low clock; Smart Timing adapts to position complexity." to "কম ঘড়িতে স্বয়ংক্রিয়ভাবে কমে; স্মার্ট টাইমিং পজিশনের জটিলতা অনুযায়ী ঠিক করে।",
        "Keep Screen On" to "স্ক্রিন অন রাখুন",
        "Bot Active" to "বট সক্রিয়",
        "On Page" to "পেজে থাকলে",
        "Premove — Black Arrow" to "প্রিমুভ — কালো অ্যারো",
        "Premove arrow color: Solid Black" to "প্রিমুভ অ্যারোর রঙ: কালো",
        "Board arrows are OFF — enable arrows to see the black premove arrow." to "বোর্ড অ্যারো বন্ধ — কালো প্রিমুভ অ্যারো দেখতে অ্যারো চালু করুন।",
        "Max Opponent Predictions" to "সর্বোচ্চ প্রতিপক্ষ অনুমান",
        "Min Trigger Confidence" to "সর্বনিম্ন ট্রিগার আত্মবিশ্বাস",
        "At least the top predicted reply is prepared; this threshold allows extra backup triggers." to "কমপক্ষে শীর্ষ অনুমানিত চালের জবাব তৈরি হয়; এই সীমা বাড়ালে অতিরিক্ত ব্যাকআপ ট্রিগার যোগ হয়।",
        "Premove Response Delay" to "প্রিমুভ রেসপন্স বিরতি",
        "Prepare Now" to "এখন প্রস্তুত করুন",
        "Cancel Premove" to "প্রিমুভ বাতিল",
        "Move (e.g. g1f3 / Nf3)" to "চাল লিখুন (যেমন g1f3 / Nf3)",
        "Arm Premove" to "প্রিমুভ আর্ম করুন",
        "Bot Profiles" to "বট প্রিসেট",
        "Custom name" to "কাস্টম নাম",
        "Safety & Human Style" to "সেফটি ও মানুষী স্টাইল",
        "Blunder Guard" to "বট ব্লান্ডার গার্ড",
        "Rejects flagged moves when a safe engine alternative exists." to "নিরাপদ বিকল্প থাকলে বট চিহ্নিত ভুল চাল বাদ দিয়ে নিরাপদ চাল বেছে নেয়।",
        "Human Variation" to "মানুষী বৈচিত্র্য",
        "Varies among top Maia candidates and humanizes delay." to "শীর্ষ Maia ক্যান্ডিডেটের মধ্যে সীমিত বৈচিত্র্য ও মানুষের মত বিরতি রাখে।",
        "Bot Value / Lookahead Blend" to "বটে Value / লুকঅ্যাহেড ব্লেন্ড",
        "Maia Human Enhance" to "বটে Value / লুকঅ্যাহেড ব্লেন্ড",
        "Bot uses Lookahead + Value scores; OFF plays pure Maia Policy order." to "বট লুকঅ্যাহেড ও Value স্কোর ব্যবহার করে; বন্ধ করলে শুধু খাঁটি Maia পলিসি ক্রম বসে।",
        "Opening Book Fast-Path" to "ওপেনিং বুক ফাস্ট-পাথ",
        "Preloaded ECO book picks first 12 plies in <5ms without engine wait." to "আগে থেকে লোড করা ECO বুক থেকে প্রথম ১২ প্লাই <৫ms-এ চাল বেছে নেয়।",
        "Opening Variety Memory" to "ওপেনিং ভ্যারাইটি মেমরি",
        "Avoids repeating the exact same opening lines from recent session games." to "এই সেশনের আগের গেমগুলোর একই ওপেনিং লাইন বারবার রিপিট করা এড়ায়।",
        "Smart Human Timing" to "স্মার্ট মানুষী টাইমিং",
        "Clock and position aware pacing; OFF keeps your exact Base Delay." to "ঘড়ি ও পজিশন অনুযায়ী বিরতি; বন্ধ করলে সেট করা মূল ডিলেই থাকে।",
        "No-Animation Instant Move" to "অ্যানিমেশন ছাড়া দ্রুত চাল",
        "Saves 150–200ms per move by skipping slide animation." to "চাল পাঠানোর সময় স্লাইড অ্যানিমেশন বাদ দিয়ে প্রতি চালে ১৫০–২০০ms বাঁচায়।",
        "Session Safety" to "সেশন সেফটি",
        "Auto-Play Next Game" to "পরবর্তী গেমে অটো-প্লে",
        "Off by default: pauses on a new game until you press Resume." to "ডিফল্ট বন্ধ: নতুন গেমে আপনি Resume না দেওয়া পর্যন্ত বিরতি থাকে।",
        "Reset Bot Settings to Default" to "বট সেটিংস ডিফল্টে ফেরান",
        "Recent Bot Activity" to "সাম্প্রতিক বট কার্যক্রম",
        "No bot moves executed yet in this session." to "এই সেশনে এখনো কোনো বট চাল বসানো হয়নি।",
        "Maia Pure Policy Mode" to "Maia খাঁটি পলিসি মোড",
        "Maia Human · Policy-led" to "Maia হিউম্যান · পলিসি প্রধান",
        "Maia Value · Value-led" to "Maia ভ্যালু · ভ্যালু প্রধান",
        "Maia Balanced · Policy + Value" to "Maia ব্যালেন্সড · পলিসি + ভ্যালু",

        // Display tab
        "Board Appearance" to "বোর্ডের চেহারা",
        "Display Preset" to "ডিসপ্লে প্রিসেট",
        "Minimal" to "মিনিমাল",
        "Stealth" to "স্টিলথ",
        "Pro" to "প্রো",
        "Board Overlays" to "বোর্ড ওভারলে",
        "Arrows" to "অ্যারো",
        "Primary Maia Arrows" to "প্রাইমারি Maia অ্যারো",
        "Show Primary ELO Maia candidates" to "প্রাইমারি ELO-র Maia ক্যান্ডিডেট দেখায়",
        "Secondary Maia Arrows" to "সেকেন্ডারি Maia অ্যারো",
        "Include Secondary ELO Maia candidates" to "সেকেন্ডারি ELO-র Maia ক্যান্ডিডেট অন্তর্ভুক্ত করে",
        "Top-3 Candidate Arrows" to "টপ-৩ ক্যান্ডিডেট অ্যারো",
        "Show all 3 Maia candidates on board" to "বোর্ডে সব ৩টি Maia ক্যান্ডিডেট দেখায়",
        "Threat Arrow" to "থ্রেট অ্যারো",
        "Board Tactics & Threats" to "বোর্ড ট্যাকটিক্স ও থ্রেট",
        "Arrow Opacity" to "অ্যারোর স্বচ্ছতা",
        "Board markers" to "বোর্ড মার্কার",
        "Eval Bar & Move Badges" to "ইভাল বার ও মুভ ব্যাজ",
        "Glass eval bar, rating pills & badges" to "গ্লাস ইভাল বার, রেটিং পিল ও ব্যাজ",
        "King Safety on Board" to "বোর্ডে কিং সেফটি",
        "Safe / Open / Risk badges on King" to "কিংয়ে নিরাপদ / খোলা / ঝুঁকি ব্যাজ",
        "Board Appearance & Tactics" to "বোর্ডের চেহারা ও ট্যাকটিক্স",
        "Stealth Dots active" to "স্টিলথ ডট চালু",
        "Full Maia candidate arrows" to "ফুল Maia ক্যান্ডিডেট অ্যারো",
        "Forks, pins, threats & hanging pieces" to "ফর্ক, পিন, থ্রেট ও হ্যাংয়িং পিস",
        "Theme & Style" to "থিম ও স্টাইল",
        "Arrow Colors" to "অ্যারোর রঙ",
        "Maia #1 (Human)" to "Maia #1 (মানুষী)",
        "Select an arrow color:" to "অ্যারোর রঙ বেছে নিন:",
        "Interface & Sound" to "ইন্টারফেস ও সাউন্ড",
        "Sound & Haptic Alerts" to "সাউন্ড ও হ্যাপটিক সতর্কতা",
        "Micro-tones & vibration on Blunder & Mate" to "ব্লান্ডার ও মেটে হালকা টোন ও ভাইব্রেশন",
        "Built-in Ad Blocker" to "বিল্ট-ইন বিজ্ঞাপন ব্লকার",
        "Block ads inside Chess Studio" to "চেস স্টুডিওর ভেতরের বিজ্ঞাপন ব্লক করে",
        "Zen Board Mode" to "জেন বোর্ড মোড",
        "Clean distraction-free board UI" to "পরিষ্কার, মনোযোগ-বিঘ্নহীন বোর্ড UI",
        "Tablet Docked Side-Panel" to "ট্যাবলেট ডকড সাইড-প্যানেল",
        "Dock Studio flush to right edge" to "ডান প্রান্তে স্টুডিও প্যানেল ডক করে",
        "Maintenance" to "রক্ষণাবেক্ষণ",
        "Reset Dock Position" to "ডকের অবস্থান রিসেট",
        "Reset Display Settings" to "ডিসপ্লে সেটিংস রিসেট",
        "Display defaults restored" to "ডিসপ্লে সেটিংস ডিফল্টে ফিরেছে",
        "Maia Candidates Card Style" to "Maia ক্যান্ডিডেট কার্ড স্টাইল",
        "Classic Card" to "ক্লাসিক কার্ড",
        "Pill Shape" to "পিল শেইপ",
        "Pill" to "পিল",
        "Card" to "কার্ড",
        "TURBO" to "টার্বো",
        "Switch engine" to "ইঞ্জিন বদলান",
        "Arrow Style Lab" to "অ্যারো স্টাইল ল্যাব",
        "Arrow Shape & Motion" to "অ্যারোর ধরন ও গতি",
        "Neon" to "নিয়ন",
        "Dashed" to "ড্যাশড",
        "Arrow Thickness" to "অ্যারোর পুরুত্ব",
        "Arrow Entrance Animation" to "অ্যারো অ্যানিমেশন",
        "Smooth highlight and ripple motion for new arrows" to "নতুন অ্যারোর জন্য স্মুথ হাইলাইট ও রিপল মোশন",
        "Gesture Layer" to "জেসচার লেয়ার",
        "Panel Gestures" to "প্যানেল জেসচার",
        "Tap header: Engine · Double-tap: Arrows · Long-press: Controls · Swipe: Flip" to
            "হেডারে ট্যাপ: ইঞ্জিন · ডাবল-ট্যাপ: অ্যারো · লং-প্রেস: কন্ট্রোল · সোয়াইপ: বোর্ড উল্টান",
        "Check for App Update (GitHub)" to "অ্যাপ আপডেট চেক করুন (GitHub)",
        "Restores the floating dock to bottom-right if dragged off-screen." to "ডক স্ক্রিনের বাইরে গেলে bottom-right-এ ফিরিয়ে আনে।",
        "Uses root (su) to set oom_score_adj = -500 so Android does not kill the 79M model in background." to
            "Root (su) দিয়ে প্রসেসের oom_score_adj = -500 সেট করে যাতে Android ব্যাকগ্রাউন্ডে 79M মডেল কিল না করে।",

        // Model manager & Root screens
        "Maia-3 Model Manager" to "Maia-3 মডেল ম্যানেজার",
        "Auto-Switch by Time Control" to "টাইম কন্ট্রোল অনুযায়ী অটো-সুইচ",
        "Bullet 5M · Blitz 23M · Rapid 79M" to "বুলেট 5M · ব্লিৎজ 23M · র‍্যাপিড 79M",
        "Bullet · 5M / Blitz · 23M / Rapid · 79M" to "বুলেট · 5M / ব্লিৎজ · 23M / র‍্যাপিড · 79M",
        "Run Live Self-Test" to "লাইভ সেলফ-টেস্ট চালান",
        "Running Benchmark..." to "বেঞ্চমার্ক চলছে...",
        "Running Live Self-Test..." to "লাইভ সেলফ-টেস্ট চলছে...",
        "Import Local ONNX" to "লোকাল ONNX ইমপোর্ট",
        "Delete Model" to "মডেল মুছুন",
        "Installed Models" to "ইনস্টল করা মডেল",
        "Loading ONNX..." to "ONNX লোড হচ্ছে...",
        "No ONNX active" to "কোনো ONNX সক্রিয় নেই",
        "Anti-Kill RAM Lock" to "অ্যান্টি-কিল RAM লক",
        "Keep ONNX model alive in RAM" to "ONNX মডেল RAM-এ সচল রাখে",
        "Prime-Core CPU Boost" to "প্রাইম-কোর CPU বুস্ট",
        "Pin ONNX threads to performance cores" to "ONNX থ্রেডগুলো পারফরম্যান্স কোরে ফিক্স করে",
        "144Hz Refresh Rate Lock" to "144Hz রিফ্রেশ রেট লক",
        "Lock max display FPS while playing" to "খেলার সময় ডিসপ্লের সর্বোচ্চ FPS লক করে",

        // Pill, command bar, move card, telemetry
        "Switching model" to "মডেল বদল হচ্ছে",
        "Engine active" to "ইঞ্জিন সচল",
        "Model offline" to "মডেল অফলাইন",
        "Loading" to "লোডিং",
        "Model" to "মডেল",
        "Switching ONNX slot..." to "ONNX স্লট বদল হচ্ছে...",
        "No ONNX model loaded" to "কোনো ONNX মডেল লোড হয়নি",
        "Eval" to "ইভাল",
        "Open Studio" to "স্টুডিও খুলুন",
        "Flip" to "উল্টান",
        "Sync" to "সিঙ্ক",
        "Controls" to "কন্ট্রোল",
        "Hide" to "লুকান",
        "Expand controls" to "কন্ট্রোল প্রসারিত",
        "Expand bot panel" to "বট প্যানেল প্রসারিত",
        "Collapse bot panel" to "বট প্যানেল সংকুচিত",
        "Bot settings" to "বট সেটিংস",
        "Turn bot off" to "বট বন্ধ করুন",
        "Turn bot on" to "বট চালু করুন",
        "Resume bot" to "বট আবার শুরু করুন",
        "Pause bot" to "বট বিরতি করুন",
        "Maia Candidates" to "Maia ক্যান্ডিডেট",
        "Trap Tendency" to "ট্র্যাপ সম্ভাবনা",
        "Opening Traps" to "ওপেনিং ট্র্যাপ",
        "How often Maia hunts opening traps" to "Maia কত ঘন ঘন ওপেনিং ট্র্যাপ ধরবে",
        "Pill-Shaped Candidate Rows" to "পিল আকারের ক্যান্ডিডেট সারি",
        "Slim rounded pill rows in Maia Candidates card" to "Maia ক্যান্ডিডেট কার্ডে স্লিম রাউন্ডেড পিল সারি",
        "Tactical risk" to "ট্যাকটিক্যাল ঝুঁকি",
        "Avoid" to "এড়িয়ে চলুন",
        "Safe" to "নিরাপদ",
        "Even" to "সমান",
        "Don't Play" to "খেলবেন না",

        // Premove & bot status strings (used in render-time status translation)
        "Premove idle" to "প্রিমুভ নিষ্ক্রিয়",
        "Maia is preparing smart premove..." to "Maia স্মার্ট প্রিমুভ প্রস্তুত করছে...",
        "Site premove cancel pending — guarding turn sync..." to "সাইট প্রিমুভ বাতিল অপেক্ষমাণ — টার্ন সিঙ্ক সুরক্ষা...",
        "Position changed before premove armed" to "প্রিমুভ আর্মের আগে পজিশন বদলেছে",
        "Smart premove cancelled (bot inactive)" to "স্মার্ট প্রিমুভ বাতিল (বট নিষ্ক্রিয়)",
        "Planned response no longer legal — premove cancelled" to "পরিকল্পিত জবাব আর বৈধ নয় — প্রিমুভ বাতিল",
        "Manual premove tracking stopped (bot paused)" to "ম্যানুয়াল প্রিমুভ ট্র্যাকিং বন্ধ (বট বিরতি)",
        "Turn moved before queued premove — premove state cleared" to "কিউ হওয়া প্রিমুভের আগেই পালা এগিয়েছে — প্রিমুভ স্টেট পরিষ্কার",
        "Smart premove preparation timed out" to "স্মার্ট প্রিমুভ প্রস্তুতির সময়সীমা শেষ",
        "Smart premove cancelled" to "স্মার্ট প্রিমুভ বাতিল",
        "Smart premove expired without trigger" to "ট্রিগার না মিলে স্মার্ট প্রিমুভের মেয়াদ শেষ",
        "Board changed — stale premove cleared" to "বোর্ড বদলেছে — পুরনো প্রিমুভ পরিষ্কার",
        "Manual premove guard released" to "ম্যানুয়াল প্রিমুভ গার্ড মুক্ত",
        "Site premove did not fire — normal bot turn resumes" to "সাইট প্রিমুভ বসেনি — স্বাভাবিক বট টার্ন ফিরেছে",
        "Site premove safety timer expired" to "সাইট প্রিমুভ সেফটি টাইমার শেষ",
        "Premove cancelled — position or bot state changed" to "প্রিমুভ বাতিল — পজিশন বা বট অবস্থা বদলেছে",
        "Smart premove could not arm — normal bot active" to "স্মার্ট প্রিমুভ আর্ম হয়নি — স্বাভাবিক বট সক্রিয়",
        "Premove cancelled — manual mode" to "প্রিমুভ বাতিল — ম্যানুয়াল মোড",
        "Maia model is not loaded yet" to "Maia মডেল এখনো লোড হয়নি",
        "Smart premove is for single-side bot modes, not Bot vs Bot" to "স্মার্ট প্রিমুভ এক-পক্ষ বট মোডের জন্য, বট বনাম বটের জন্য নয়",
        "Start and resume Bot first to use premove" to "প্রিমুভ ব্যবহার করতে আগে বট চালু ও রিজিউম করুন",
        "Smart premove is available during the opponent's turn" to "স্মার্ট প্রিমুভ প্রতিপক্ষের পালায় পাওয়া যায়",
        "Move not confirmed — tap Resume" to "চালটি নিশ্চিত হয়নি — আবার শুরু চাপুন",
        "Waiting for opponent's move" to "প্রতিপক্ষের চালের অপেক্ষা",
        "Game finished — no legal moves" to "খেলা শেষ — আর কোনো বৈধ চাল নেই",
        "Analyzing position..." to "পজিশন বিশ্লেষণ হচ্ছে...",
        "Waiting for a verified engine candidate..." to "যাচাইকৃত ইঞ্জিন ক্যান্ডিডেটের অপেক্ষা...",
        "Waiting for board sync..." to "বোর্ড সিঙ্কের অপেক্ষা",
        "Position updated — analyzing..." to "পজিশন বদলেছে — বিশ্লেষণ হচ্ছে...",
        "Site premove pending — guarding turn sync" to "সাইট প্রিমুভ অপেক্ষায় — টার্ন সিঙ্ক হচ্ছে",
        "Bot stopped" to "বট বন্ধ আছে",
        "Preparing board and engine..." to "বোর্ড ও ইঞ্জিন প্রস্তুত হচ্ছে...",
        "Resuming..." to "আবার শুরু হচ্ছে...",
        "Resumed automatically" to "স্বয়ংক্রিয়ভাবে আবার চালু",
        "Paused by user" to "ব্যবহারকারী বিরতি দিয়েছেন",
        "Bot settings reset to defaults" to "বট সেটিংস ডিফল্টে ফিরেছে",
        "Bot defaults restored" to "বট সেটিংস ডিফল্টে ফিরেছে",
        "Controls updated" to "নিয়ন্ত্রণ হালনাগাদ হয়েছে",
        "Settings applied — updating turn..." to "সেটিংস প্রয়োগ হয়েছে — চাল হালনাগাদ হচ্ছে...",
        "Paused: Game Review open" to "গেম রিভিউ খোলা — বট বিরতি",
        "Paused: Browsing move history" to "মুভ হিস্ট্রি দেখা হচ্ছে — বট বিরতি",
        "Paused: New game detected" to "নতুন খেলা শুরু হয়েছে — বট বিরতি",
        "Book" to "ওপেনিং বুক",
        "fixed-delay" to "স্থির বিরতি",
        "human-bullet-flow" to "মানুষী বুলেট ছন্দ",
        "human-flow" to "মানুষী ছন্দ",
        "recapture-reflex" to "রিক্যাপচার রিফ্লেক্স",
        "instinct-quick" to "ইনস্টিংক্ট দ্রুত চাল",
        "tactical-check" to "ট্যাকটিক্যাল যাচাই",
        "scramble-reflex" to "স্ক্র্যাম্বল রিফ্লেক্স",
        "scramble-guard" to "স্ক্র্যাম্বল সুরক্ষা",
        "scramble-flow" to "স্ক্র্যাম্বল ছন্দ",
        "human-verify" to "মানুষী যাচাই",
        "quick-recapture" to "দ্রুত রিক্যাপচার",
        "clear-plan" to "পরিষ্কার পরিকল্পনা",
        "complex-guard" to "জটিল সুরক্ষা",
        "complex-think" to "জটিল চিন্তা",
        "normal" to "স্বাভাবিক",
        "scramble" to "স্ক্র্যাম্বল",
        "scramble-quick" to "দ্রুত স্ক্র্যাম্বল",
        "out-of-book" to "বুক-পরবর্তী চিন্তা",
        "surprise-check" to "অবাক চাল যাচাই",
        "opening-rhythm" to "ওপেনিং ছন্দ",

        // v23.9 Display lab & controls
        "Live Arrow Lab Preview" to "লাইভ অ্যারো ল্যাব প্রিভিউ",
        "Updates style, width, glow & badge scale live" to "স্টাইল, পুরুত্ব, গ্লো ও ব্যাজ স্কেল সরাসরি বদলায়",
        "Board Badge & Tag Size" to "বোর্ড ব্যাজ ও ট্যাগ সাইজ",
        "Compact" to "ছোট",
        "Normal" to "মাঝারি",
        "Large" to "বড়",
        "Auto-Compact HUD (<15s)" to "কম সময়ে অটো-কম্প্যাক্ট (<১৫ সেকেন্ড)",
        "Auto-shrink Command & Candidates into 1-line pills in low clock" to "কম ঘড়িতে কমান্ড ও ক্যান্ডিডেট কার্ড ১-লাইনের পিল হয়",

        // Game review & changelog
        "Game Review" to "গেম রিভিউ",
        "Overview" to "সারসংক্ষেপ",
        "Key Moments" to "মূল মুহূর্ত",
        "WHITE" to "সাদা",
        "BLACK" to "কালো",
        "Prev" to "আগের",
        "Next" to "পরের",
        "View All →" to "সব দেখুন →",
        "Inspect ▶" to "দেখুন ▶",
        "Jump Site" to "সাইটে যান",
        "Move details recorded for recent moves only." to "শুধু সাম্প্রতিক চালগুলোর বিস্তারিত রেকর্ড করা আছে।",
        "Play 2+ moves to render Advantage Graph" to "অ্যাডভান্টেজ গ্রাফ দেখতে অন্তত ২টি চাল খেলুন",
        "No critical Blunders, Mistakes, Misses, or Brilliant moves yet!" to "এখনো কোনো গুরুত্বপূর্ণ ব্লান্ডার, ভুল বা ব্রিলিয়ান্ট চাল নেই!",
        "Got it" to "বুঝেছি",
        "What's New" to "নতুন কী আছে",
        "King Escape-Net Ring" to "কিং এস্কেপ-নেট রিং",
        "Show safe escape squares when King is exposed" to "রাজা বিপদে থাকলে নিরাপদ পালানোর ঘর দেখান",
        "Move Trail & Capture Ripple" to "মুভ ট্রেইল ও ক্যাপচার রিপল",
        "Highlight last move squares with capture wave" to "শেষ চালের ঘর ও ক্যাপচার ওয়েভ হাইলাইট করুন",
        "Live Eval Sparkline" to "লাইভ ইভ্যাল স্পার্কলাইন",
        "Mini momentum graph inside Maia Candidates" to "Maia Candidates কার্ডের ভেতর মিনি গ্রাফ",
        "Battery & Thermal Guard (30fps)" to "ব্যাটারি ও থার্মাল গার্ড (৩০fps)",
        "Caps continuous danger pulse rate and heavy glow halos" to "টানা পাল্স অ্যানিমেশন রেট ও ভারী গ্লো সীমিত রাখে",
        "Alert Intensity" to "অ্যালার্টের তীব্রতা",
        "Silent" to "নীরব",
        "Soft" to "হালকা",
        "Normal" to "স্বাভাবিক",
        "Strong" to "জোরালো",
        "RECENT" to "সাম্প্রতিক",

        // Wave 1 Theme, Square Glow & Color Picker
        "Theme Mode" to "থিম মোড",
        "Dark" to "ডার্ক",
        "Light" to "লাইট",
        "System" to "সিস্টেম",
        "Square Highlight Opacity" to "ঘরের হাইলাইট স্বচ্ছতা",
        "Square Glow Style" to "ঘরের গ্লো স্টাইল",
        "Subtle" to "হালকা",
        "Neon" to "নিওন",
        "Trap Arrow" to "ট্র্যাপ অ্যারো",
        "Tactical Arrow" to "ট্যাকটিক্যাল অ্যারো",
        "User Preview" to "ইউজার প্রিভিউ",
        "Premove Arrow" to "প্রিমুভ অ্যারো",
        "Restore Default Colors" to "ডিফল্ট রঙ ফিরিয়ে আনুন",
        "Restore Default" to "ডিফল্ট",
        "Apply" to "প্রয়োগ",
        "Opacity" to "স্বচ্ছতা",
        "HEX Color" to "HEX রঙ",
        "Live Board Preview" to "লাইভ বোর্ড প্রিভিউ",
        "Opening & Book Theory" to "ওপেনিং ও বুক থিওরি",
        "In Book" to "বুক চাল",
        "Out of Book" to "বুক শেষ",
        "Match Telemetry" to "ম্যাচ টেলিমেট্রি",
        "Quick Actions" to "দ্রুত অ্যাকশন",
        "Movable Book HUD Bar" to "সরানো যায় এমন বুক বার",
        "Reset Book Bar Position" to "বুক বার রিসেট",
        "Hardware Telemetry" to "হার্ডওয়্যার টেলিমেট্রি",
        "Thermal Sensor" to "থার্মাল সেন্সর",
        "CPU Peak Clock" to "সিপিইউ ক্লক",
        "RAM & App OOM" to "র‍্যাম ও OOM",
        "Display Refresh" to "ডিসপ্লে রিফ্রেশ",
        "Engine-Active Profile" to "ইঞ্জিন-সক্রিয় প্রোফাইল",
        "Adaptive Max Refresh Rate" to "সর্বোচ্চ রিফ্রেশ রেট",
        "Refresh" to "রিফ্রেশ",
        "Platform" to "প্ল্যাটফর্ম",
        "Site Sync Speed (Polling)" to "সাইট সিঙ্ক স্পিড (পোলিং)",
        "Turn Control" to "টার্ন কন্ট্রোল",
        "Game Setup" to "গেম সেটআপ",
        "No-Animation Instant Move" to "অ্যানিমেশন ছাড়া তাৎক্ষণিক চাল",
        "Opening Book Fast-Path" to "ওপেনিং বুক ফাস্ট-পাথ",
        "Opening Variety Memory" to "ওপেনিং ভ্যারাইটি মেমোরি",
        "Bot Blunder Guard" to "বট ব্লান্ডার গার্ড",
        "Live Match" to "লাইভ ম্যাচ",
        "Human AI" to "হিউম্যান AI",
        "Setup" to "সেটআপ",
        "Your Clock" to "আপনার ঘড়ি",
        "Opp Clock" to "প্রতিপক্ষ ঘড়ি",
        "Scoreboard" to "স্কোরবোর্ড",
        "Win" to "জয়",
        "Draw" to "ড্র",
        "Loss" to "হার",
        "Systems" to "সিস্টেমস",
        "Verify" to "যাচাই",
        "Book Options" to "বুক অপশন",
        "Maia ELO & Dual-ELO System" to "Maia ELO ও ডুয়াল-ELO সিস্টেম",
        "Lookahead, Intuition & Shield" to "লুকঅ্যাহেড, ইনটুইশন ও শিল্ড",
        "Bot & Human Realism Studio" to "বট ও মানুষী রিয়েলিজম স্টুডিও",
        "Blunder Shield" to "ব্লান্ডার শিল্ড",
        "Target ELO 1 (Self)" to "টার্গেট ELO ১ (নিজের)",
        "Dual-ELO Consensus" to "ডুয়াল-ELO কনসেনসাস",
        "Target ELO 2 (Opponent)" to "টার্গেট ELO ২ (প্রতিপক্ষ)",
        "Reset Dock" to "ডক রিসেট",
        "Reset Book" to "বুক রিসেট",
        "Reset Display" to "ডিসপ্লে রিসেট",
        "App Update" to "অ্যাপ আপডেট",
        "Curved" to "বাঁকানো",
        "Straight" to "সোজা",
        "Clean" to "পরিচ্ছন্ন",
        "Rank" to "র‍্যাংক",
        "Full" to "সম্পূর্ণ",
        "Corners" to "কর্নার",
        "Off" to "বন্ধ",
        "Dots" to "ডটস",
        "Top-1" to "টপ-১",
        "Top-3" to "টপ-৩",
        "Dual" to "ডুয়াল",
        "Analyze All" to "সব এনালাইজ",
        "Game Report" to "গেম রিপোর্ট",
        "Game rating" to "গেম রেটিং",
        "Accuracy by Phase" to "পর্ব অনুযায়ী সঠিকতা",
        "Start Review" to "রিভিউ শুরু করুন",
        "Explain" to "ব্যাখ্যা (Explain)",
        "AI Prompt" to "AI প্রম্পট",
        "Brilliancy" to "ব্রিলিয়ান্ট",
        "Missed" to "মিসড",
        "Forced" to "বাধ্যতামূলক",
        "Coach Assessment" to "কোচের মূল্যায়ন",
        "Evaluation Graph" to "ইভ্যালুয়েশন গ্রাফ",
        "Hide Everything" to "সব লুকান",
        "Show HUD & Arrows" to "HUD ও তীর দেখান",
        "Eye Button Transparency" to "আই বাটন স্বচ্ছতা",
        "Opacity of the floating Eye hide/show button" to "ভাসমান আই বাটনের স্বচ্ছতা (১০%-১০০%)",
        "Tap a move or graph dot to inspect details" to "বিস্তারিত দেখতে গ্রাফের ডট বা চালে ট্যাপ করুন",
        "Close details" to "বিস্তারিত বন্ধ করুন",
        "Move Classification" to "মুভ ক্লাসিফিকেশন",
        "DECISIVE MOMENT" to "গেমের নির্ধারক মুহূর্ত",
        "Re-Analyze" to "পুনরায় এনালাইজ",
        "Game Rating" to "গেম রেটিং",
        "Analysis Pending" to "এনালাইসিস বাকি আছে",
        "Analyzing game..." to "গেম এনালাইজ হচ্ছে...",
        "Brilliant" to "ব্রিলিয়ান্ট",
        "Miss" to "মিস",
        "Played like" to "পারফরম্যান্স রেটিং",
        "Key moments" to "মূল মুহূর্তগুলো",
        "More moments" to "আরও মুহূর্ত",
        "Other moves" to "অন্যান্য চাল",
        "By phase" to "পর্ব অনুযায়ী",
        "More detail" to "আরও বিস্তারিত",
        "Less detail" to "সংক্ষিপ্ত দেখুন",
        "Guided Review" to "গাইডেড রিভিউ",
        "Human moves" to "মানবিক চাল (Maia-3)",
        "Retry" to "আবার চেষ্টা করুন",
        "Hint" to "হিন্ট",
        "Best move" to "সেরা চাল",
        "Show why" to "কারণ দেখুন",
        "Continue" to "চালিয়ে যান",
        "Try again" to "পুনরায় চেষ্টা",
        "Summary" to "সামারি",
        "Retry mistakes" to "ভুলগুলো রি-ট্রাই",
        "Opening" to "ওপেনিং",
        "Middlegame" to "মিডলগেম",
        "Endgame" to "এন্ডগেম",
        "Timing" to "টাইমিং",
        "Premove" to "প্রিমুভ",
        "Mechanics" to "মেকানিক্স",
        "Queue" to "কিউ",
        "Appearance" to "চেহারা",
        "Overlays" to "ওভারলে",
        "Colors" to "রঙ",
        "HUD" to "HUD",
        "Available" to "উপলব্ধ",
        "Apply Color" to "রঙ বসান",
        "Choose Option · Tap to switch" to "অপশন বেছে নিন · ফিচার বদলাতে ট্যাপ করুন"
    )

    /** Bengali strings that were hardcoded in source so English mode can also render them in English. */
    private val bnSourceToEn: Map<String, String> = mapOf(
        "নিজের আর প্রতিপক্ষের ELO সমান ধরে Maia-র সবচেয়ে সলিড চাল বাছাই করে।" to
            "Treats self and opponent ELO as equal for solid Maia selection.",
        "ON রাখুন (বিশেষ করে ১৮০০+ প্রতিপক্ষের বিরুদ্ধে)" to
            "Keep ON (especially vs 1800+ opponents).",
        "প্রতিপক্ষের রেটিং অনুযায়ী ট্র্যাপ স্টাইল চাইলে OFF রাখতে পারেন।" to
            "Turn OFF if you want rating-specific opponent trap styles.",
        "Maia-র শীর্ষ চালগুলোর বিরুদ্ধে প্রতিপক্ষের জবাব ২ ধাপ এগিয়ে Maia Value দিয়ে যাচাই করে।" to
            "Checks opponent replies 2 plies ahead with Maia Value for top Maia moves.",
        "Blitz/Rapid ও স্বাভাবিক Bullet ঘড়িতে ON রাখুন।" to
            "Keep ON in Blitz/Rapid and normal Bullet clocks.",
        "১২-০ ধাপের instant policy চাইলে বা খুব কম ঘড়িতে OFF করুন।" to
            "Turn OFF for pure 1-step policy instinct or very low clock.",
        "Maia Value-তে বড় পড়তি, পিস হ্যাং বা Mate-in-1 ধরলে লাল সতর্কতা দেখায় এবং নিরাপদ Maia চালকে #1 করে।" to
            "Flags big Maia Value drops, hanging pieces or Mate-in-1 in red and promotes a safe Maia move to #1.",
        "সাধারণ খেলায় ON রাখুন — এন্ডগেমে অটোমেটিক আরও স্পষ্ট থ্রেশহোল্ড ব্যবহার করে।" to
            "Keep ON in normal play — uses a sharper threshold automatically in endgames.",
        "সতর্কতা ছাড়া অপরিবর্তিত Maia ranking দেখতে চাইলে OFF করুন।" to
            "Turn OFF to view raw unflagged Maia ranking without warnings.",
        "Root (su) দিয়ে প্রসেসের oom_score_adj = -500 সেট করে যাতে Android ব্যাকগ্রাউন্ডে 79M মডেল কিল না করে।" to
            "Uses root (su) to set oom_score_adj = -500 so Android does not kill the 79M model in background.",
        "Root থাকলে ON রাখুন।" to
            "Keep ON when root is available.",
        "নন-রুট ডিভাইসে এটি সেফলি কোনো কাজ করে না।" to
            "Safely does nothing on non-rooted devices.",
        "taskset + renice -n -10 দিয়ে ONNX থ্রেডগুলোকে হাই-পারফরম্যান্স কোরে চালায়।" to
            "Pins ONNX threads to high-performance cores via taskset + renice -n -10.",
        "বুলেট গেমে দ্রুত ইনফারেন্সের জন্য ON রাখুন।" to
            "Keep ON for faster inference in Bullet games.",
        "ব্যাটারি সেভ করতে চাইলে OFF রাখতে পারেন।" to
            "Turn OFF to save battery.",
        "গেম চলাকালীন ডিসপ্লে 144Hz-এ লক রাখে এবং অ্যাপ থেকে বের হলে অটোমেটিক রিস্টোর করে।" to
            "Locks display refresh to 144Hz during games and restores automatically on exit.",
        "OnePlus Pad 4-এ স্মুথ অ্যারো অ্যানিমেশনের জন্য ON রাখুন।" to
            "Keep ON for smooth arrow animations on OnePlus Pad 4.",
        "ব্যাটারি বাঁচাতে চাইলে OFF রাখুন।" to
            "Turn OFF to conserve battery.",
        "Edge WDL Advantage Bar" to "এজ WDL অ্যাডভান্টেজ বার",
        "Piece Danger Heatmap" to "পিস বিপদ হিটম্যাপ",
        "Square Control Tint" to "স্কোয়ার নিয়ন্ত্রণ টিন্ট",
        "Mate Radar" to "মেট রাডার",
        "Passed Pawns" to "পাসড পন",
        "King Escape Net" to "কিং এস্কেপ নেট",
        "Move Trail & Ripple" to "চাল ট্রেইল ও রিপল",
        "Glass Panel Opacity" to "গ্লাস প্যানেল স্বচ্ছতা",
        "HUD & Maintenance" to "HUD ও রক্ষণাবেক্ষণ",
        "Square Highlight" to "স্কোয়ার হাইলাইট",
        "Glow Style" to "গ্লো স্টাইল",
        "Pulse" to "পালস"
    )

    private val bnToEn: Map<String, String> =
        enToBn.entries.associate { (k, v) -> v to k } + bnSourceToEn

    fun t(bn: Boolean, text: String): String {
        if (text.isBlank()) return text
        if (bn) {
            enToBn[text]?.let { return it }
            if (bnToEn.containsKey(text)) return text // already Bengali
            return translatePatternToBn(text) ?: text
        } else {
            bnToEn[text]?.let { return it }
            if (enToBn.containsKey(text)) return text // already English
            return translatePatternToEn(text) ?: text
        }
    }

    fun localizeConfig(bn: Boolean, configLabel: String): String {
        if (!configLabel.contains("·")) return t(bn, configLabel)
        return configLabel.split("·").joinToString(" · ") { t(bn, it.trim()) }
    }

    private fun translatePatternToBn(s: String): String? {
        Regex("^(\\d+) moves$").matchEntire(s)?.let { return "${it.groupValues[1]}টি চাল" }
        Regex("^Est\\. (\\d+)$").matchEntire(s)?.let { return "আনুমানিক ${it.groupValues[1]}" }
        Regex("^Value -(\\d+)%$").matchEntire(s)?.let { return "Value -${it.groupValues[1]}%" }
        Regex("^Hangs -(\\d+)$").matchEntire(s)?.let { return "হ্যাং -${it.groupValues[1]}" }
        Regex("^Selected (.+?) · (.+?) · waiting (.+?)s$").matchEntire(s)?.let { m ->
            val (san, src, sec) = m.destructured
            return "চাল নির্বাচিত: $san · ${t(true, src)} · অপেক্ষা ${sec}s"
        }
        Regex("^Sending (.+?) to site\\.\\.\\.$").matchEntire(s)?.let { return "${it.groupValues[1]} সাইটে পাঠানো হচ্ছে..." }
        Regex("^Confirming (.+?) with direct touch\\.\\.\\.$").matchEntire(s)?.let { return "${it.groupValues[1]} সরাসরি টাচ দিয়ে নিশ্চিত করা হচ্ছে..." }
        Regex("^Sending one-shot (.+?)\\.\\.\\.$").matchEntire(s)?.let { return "এক-বারের চাল ${it.groupValues[1]} পাঠানো হচ্ছে..." }
        Regex("^Profile applied: (.+)$").matchEntire(s)?.let { return "প্রোফাইল বসেছে: ${it.groupValues[1]}" }
        Regex("^Live Accuracy: (\\d+)% · (\\d+) moves$").matchEntire(s)?.let {
            return "লাইভ একুরেসি: ${it.groupValues[1]}% · ${it.groupValues[2]} চাল"
        }
        Regex("^(\\d+) Models Installed$").matchEntire(s)?.let { return "${it.groupValues[1]}টি মডেল ইনস্টল করা" }
        Regex("^(\\d+)/3 performance tweaks on$").matchEntire(s)?.let { return "${it.groupValues[1]}/3টি পারফরম্যান্স টিউন সচল" }
        Regex("^(\\d+)/3 Slots$").matchEntire(s)?.let { return "${it.groupValues[1]}/3 স্লট" }
        Regex("^Top (\\d+)$").matchEntire(s)?.let { return "শীর্ষ ${it.groupValues[1]}" }
        Regex("^Smart premove armed \\((\\d+) trigger(s?)\\)(.*?) · top trigger (\\d+)%$").matchEntire(s)?.let {
            return "স্মার্ট প্রিমুভ আর্মড (${it.groupValues[1]}টি ট্রিগার)${it.groupValues[3]} · শীর্ষ ট্রিগার ${it.groupValues[4]}%"
        }
        Regex("^Manual premove queued on site \\(black arrow\\) · (.+)$").matchEntire(s)?.let {
            return "সাইটে ম্যানুয়াল প্রিমুভ কিউ হয়েছে (কালো অ্যারো) · ${it.groupValues[1]}"
        }
        Regex("^Opponent moved — confirming site premove (.+)\\.\\.\\.$").matchEntire(s)?.let {
            return "প্রতিপক্ষ চালেছে — সাইট প্রিমুভ ${it.groupValues[1]} নিশ্চিত হচ্ছে..."
        }
        Regex("^Trigger (.+?) matched$").matchEntire(s)?.let { return "ট্রিগার ${it.groupValues[1]} মিলেছে" }
        Regex("^Manual premove played: (.+)$").matchEntire(s)?.let { return "ম্যানুয়াল প্রিমুভ বসেছে: ${it.groupValues[1]}" }
        Regex("^Premove cancelled — opponent played (.+)$").matchEntire(s)?.let {
            return "প্রিমুভ বাতিল — প্রতিপক্ষ ${it.groupValues[1]} চালেছে"
        }
        Regex("^(.+) active · Auto-Switch (ON|OFF)$").matchEntire(s)?.let {
            val sw = if (it.groupValues[2] == "ON") "চালু" else "বন্ধ"
            return "${it.groupValues[1]} সক্রিয় · অটো-সুইচ $sw"
        }
        Regex("^Apply Opponent ELO \\((\\d+) \\+(\\d+)\\)$").matchEntire(s)?.let {
            return "প্রতিপক্ষের ELO প্রয়োগ করুন (${it.groupValues[1]} +${it.groupValues[2]})"
        }
        Regex("^Auto-Match Opp ELO \\((\\d+) \\+(\\d+)\\)$").matchEntire(s)?.let {
            return "অটো-ম্যাচ প্রতিপক্ষ ELO (${it.groupValues[1]} +${it.groupValues[2]})"
        }
        Regex("^Auto-Match Opp ELO \\(\\+(\\d+)\\)$").matchEntire(s)?.let {
            return "অটো-ম্যাচ প্রতিপক্ষ ELO (+${it.groupValues[1]})"
        }
        return null
    }

    private fun translatePatternToEn(s: String): String? {
        Regex("^(\\d+)টি চাল$").matchEntire(s)?.let { return "${it.groupValues[1]} moves" }
        Regex("^আনুমানিক (\\d+)$").matchEntire(s)?.let { return "Est. ${it.groupValues[1]}" }
        Regex("^হ্যাং -(\\d+)$").matchEntire(s)?.let { return "Hangs -${it.groupValues[1]}" }
        Regex("^চাল নির্বাচিত: (.+?) · (.+?) · অপেক্ষা (.+?)s$").matchEntire(s)?.let { m ->
            val (san, src, sec) = m.destructured
            return "Selected $san · ${t(false, src)} · waiting ${sec}s"
        }
        Regex("^(.+?) সাইটে পাঠানো হচ্ছে\\.\\.\\.$").matchEntire(s)?.let { return "Sending ${it.groupValues[1]} to site..." }
        Regex("^(.+?) সরাসরি টাচ দিয়ে নিশ্চিত করা হচ্ছে\\.\\.\\.$").matchEntire(s)?.let {
            return "Confirming ${it.groupValues[1]} with direct touch..."
        }
        Regex("^এক-বারের চাল (.+?) পাঠানো হচ্ছে\\.\\.\\.$").matchEntire(s)?.let { return "Sending one-shot ${it.groupValues[1]}..." }
        Regex("^প্রোফাইল বসেছে: (.+)$").matchEntire(s)?.let { return "Profile applied: ${it.groupValues[1]}" }
        Regex("^লাইভ একুরেসি: (\\d+)% · (\\d+) চাল$").matchEntire(s)?.let {
            return "Live Accuracy: ${it.groupValues[1]}% · ${it.groupValues[2]} moves"
        }
        Regex("^(\\d+)টি মডেল ইনস্টল করা$").matchEntire(s)?.let { return "${it.groupValues[1]} Models Installed" }
        Regex("^(\\d+)/3টি পারফরম্যান্স টিউন সচল$").matchEntire(s)?.let { return "${it.groupValues[1]}/3 performance tweaks on" }
        Regex("^শীর্ষ (\\d+)$").matchEntire(s)?.let { return "Top ${it.groupValues[1]}" }
        return null
    }
}

internal fun uiTr(bn: Boolean, en: String, bnText: String): String = if (bn) bnText else en
