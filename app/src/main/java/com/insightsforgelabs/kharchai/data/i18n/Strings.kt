package com.insightsforgelabs.kharchai.data.i18n

interface AppStrings {
    val appName: String
    val welcome: String
    val getStarted: String
    val createProfile: String
    val nameLabel: String
    val pinLabel: String
    val optional: String
    val continueText: String
    val enterCode: String
    val activate: String
    val activationHint: String
    val monthTotal: String
    val categoryBreakdown: String
    val unusualAlerts: String
    val forecast: String
    val addExpense: String
    val amount: String
    val category: String
    val note: String
    val save: String
    val drafts: String
    val confirm: String get() = "Confirm"
    val edit: String
    val discard: String
    val subscriptions: String
    val askAi: String
    val aiExplanation: String
    val downloadModel: String
    val comingSoon: String
    val language: String
    val profile: String
    val exportCsv: String
    val privacy: String
    val version: String
    val checkUpdates: String
    val back: String
    val cancel: String
    val delete: String
    val yes: String
    val no: String
    val noExpensesYet: String
    val noDrafts: String
    val settings: String
    val home: String
    val insights: String
    val selectCategory: String
    val expenseSaved: String
    val draftConfirmed: String
    val draftDiscarded: String
    val csvExported: String
    val noUpdates: String
    val updateAvailable: String
    val invalidCode: String
    val activatedSuccess: String
    val skip: String
    val english: String
    val hindi: String
    val tamil: String
    val telugu: String
    val sourceManual: String
    val sourceSms: String
    val sourceNotification: String
    val sourceVoice: String
    val activationInvalid: String get() = "That code did not work. Check it and try again."
    val activationTitle: String get() = "Enter your activation code"
    val aiComingSoon: String get() = "Coming in a beta update"
    val aiDescription: String get() = "Download the local AI model once (~400-500 MB) and ask questions about your money in plain language. Fully offline after download."
    val aiDownloadButton: String get() = "Download Local AI model"
    val aiCloudTitle: String get() = "Ask AI (Kimi)"
    val aiCloudDesc: String get() = "Ask questions about your money in plain language. Works online via Kimi; when offline, built-in rules answer basic questions. Only anonymous totals are sent, never transaction details."
    val aiOfflinePackTitle: String get() = "Optional: offline AI pack"

    val aiDownloadSize: String get() = "One-time download, ~400-500 MB. Best on Wi-Fi."
    val aiTitle: String get() = "Ask AI about your money"
    val amountLabel: String get() = "Amount"
    val categoryLabel: String get() = "Category"
    val editCategory: String get() = "Edit category"
    val balanceLabel: String get() = "Balance"
    val creditsLabel: String get() = "Credits"
    val debitsLabel: String get() = "Debits"
    val viewTransactions: String get() = "View transactions"
    val viewPlanned: String get() = "View planned"
    val continueLabel: String get() = "Continue"
    val draftsTitle: String get() = "Confirm expenses"
    val homeTitle: String get() = "This month"
    val insightsTitle: String get() = "Insights"
    val noExpenses: String get() = "No expenses yet. Add your first one."
    val noteLabel: String get() = "Note (optional)"
    val onboardingSubtitle: String get() = "Private by default. Online features are always your choice."
    val onboardingWelcome: String get() = "Welcome to KharchAI"
    val pinHint: String get() = "PIN"
    val pinOptional: String get() = "4–6 digits, optional"
    val privacyInfo: String get() = "Offline by default. Safe builds have no SMS or Internet permission. In full-SMS builds, online AI, telemetry, rules, and update checks run only when you enable them or start them yourself."
    val profileNameHint: String get() = "Your name"
    val settingsTitle: String get() = "Settings"
    val unusualAlert: String get() = "Unusual spend"
    val appearance: String get() = "Appearance"
    val themeSystem: String get() = "Follow system"
    val themeLight: String get() = "Light"
    val themeDark: String get() = "Dark"
    val syncHistoryTitle: String get() = "Sync SMS history"
    val syncHistoryDesc: String get() = "Import past bank/UPI transactions from your SMS inbox"
    val syncHistoryDone: String get() = "Imported %d expenses from SMS history"
    val syncHistoryNone: String get() = "No new transactions found in SMS history"
    val suggestionsTitle: String get() = "Suggestions"
    val suggestionsAction: String get() = "What you can do"
    val historyTitle: String get() = "History"
    val briefingTitle: String get() = "Your briefing"
    val recentTitle: String get() = "Recent"
    val historyEmpty: String get() = "No expenses yet — add one or sync SMS history"
    val draftLabel: String get() = "Draft"
    val recategorizeTitle: String get() = "Recategorize expenses"
    val recategorizeDone: String get() = "Recategorized %d expenses"
    val aiReady: String get() = "Model downloaded. On-device inference is not available in this build."
    val aiReadyDesc: String get() = "The on-device model is downloaded. Natural-language insights arrive in the next update — fully offline."
    val aiDeleteModel: String get() = "Delete model"
    val aiDownloadFailed: String get() = "Download failed"
    val aiRetry: String get() = "Retry"
    val aiAskHint: String get() = "Ask about your money"
    val aiAskButton: String get() = "Ask"
    val incomeThisMonth: String get() = "Income this month"
    val runwayLeft: String get() = "Runway left"
    val leakTitle: String get() = "Where money went"

    // New strings
    val needsReviewFilter: String get() = "Needs review"
    val saveAsRule: String get() = "Save as rule for this merchant"
    val applyToSimilar: String get() = "Apply to similar past transactions"
    val backupEncrypted: String get() = "Backup now (encrypted)"
    val restoreBackup: String get() = "Restore backup"
    val exportJson: String get() = "Export JSON"
    val keepSyncRunning: String get() = "Keep sync running in background"
    val smsNotGranted: String get() = "SMS access not granted — you can still add expenses manually or enable notification access"
}

object EnStrings : AppStrings {
    override val appName = "KharchAI"
    override val welcome = "Welcome to KharchAI"
    override val getStarted = "Get Started"
    override val createProfile = "Create Your Profile"
    override val nameLabel = "Name"
    override val pinLabel = "PIN"
    override val optional = "Optional"
    override val continueText = "Continue"
    override val enterCode = "Enter Activation Code"
    override val activate = "Activate"
    override val activationHint = "Code starts with KHARCHAI-"
    override val monthTotal = "This Month"
    override val categoryBreakdown = "Categories"
    override val unusualAlerts = "Unusual Spending"
    override val forecast = "Next Month Forecast"
    override val addExpense = "Add Expense"
    override val amount = "Amount"
    override val category = "Category"
    override val note = "Note"
    override val save = "Save"
    override val drafts = "Drafts"
    override val confirm = "Confirm"
    override val edit = "Edit"
    override val discard = "Discard"
    override val subscriptions = "Subscriptions"
    override val askAi = "Ask AI"
    override val aiExplanation = "Qwen model, ~400-500 MB, one-time download, then fully offline"
    override val downloadModel = "Download Local AI Model"
    override val comingSoon = "Coming in beta update"
    override val language = "Language"
    override val profile = "Profile"
    override val exportCsv = "Export CSV"
    override val privacy = "Privacy"
    override val version = "Version"
    override val checkUpdates = "Check for Updates"
    override val back = "Back"
    override val cancel = "Cancel"
    override val delete = "Delete"
    override val yes = "Yes"
    override val no = "No"
    override val noExpensesYet = "No expenses yet"
    override val noDrafts = "No drafts"
    override val settings = "Settings"
    override val home = "Home"
    override val insights = "Insights"
    override val selectCategory = "Select Category"
    override val expenseSaved = "Expense saved"
    override val draftConfirmed = "Draft confirmed"
    override val draftDiscarded = "Draft discarded"
    override val csvExported = "CSV exported"
    override val noUpdates = "No updates available"
    override val updateAvailable = "Update available"
    override val invalidCode = "Invalid activation code"
    override val activatedSuccess = "Activated successfully"
    override val skip = "Skip"
    override val english = "English"
    override val hindi = "Hindi"
    override val tamil = "Tamil"
    override val telugu = "Telugu"
    override val sourceManual = "Manual"
    override val sourceSms = "SMS"
    override val sourceNotification = "Notification"
    override val sourceVoice = "Voice"
    override val needsReviewFilter = "Needs review"
    override val saveAsRule = "Save as rule for this merchant"
    override val applyToSimilar = "Apply to similar past transactions"
    override val backupEncrypted = "Backup now (encrypted)"
    override val restoreBackup = "Restore backup"
    override val exportJson = "Export JSON"
    override val keepSyncRunning = "Keep sync running in background"
    override val smsNotGranted = "SMS access not granted — you can still add expenses manually or enable notification access"
}

object HiStrings : AppStrings {
    override val appName = "KharchAI"
    override val welcome = "KharchAI में आपका स्वागत है"
    override val getStarted = "शुरू करें"
    override val createProfile = "अपनी प्रोफाइल बनाएं"
    override val nameLabel = "नाम"
    override val pinLabel = "पिन"
    override val optional = "वैकल्पिक"
    override val continueText = "जारी रखें"
    override val enterCode = "सक्रियण कोड दर्ज करें"
    override val activate = "सक्रिय करें"
    override val activationHint = "कोड KHARCHAI- से शुरू होता है"
    override val monthTotal = "इस महीना"
    override val categoryBreakdown = "श्रेणियां"
    override val unusualAlerts = "असामान्य खर्च"
    override val forecast = "अगले महीने का अनुमान"
    override val addExpense = "खर्च जोड़ें"
    override val amount = "राशि"
    override val category = "श्रेणी"
    override val note = "नोट"
    override val save = "सहेजें"
    override val drafts = "ड्राफ्ट"
    override val confirm = "पुष्टि करें"
    override val edit = "संपादित करें"
    override val discard = "निरस्त करें"
    override val subscriptions = "सदस्यताएं"
    override val askAi = "AI से पूछें"
    override val aiExplanation = "Qwen मॉडल, ~400-500 MB, एक बार डाउनलोड, फिर पूरी तरह ऑफलाइन"
    override val downloadModel = "स्थानीय AI मॉडल डाउनलोड करें"
    override val comingSoon = "बीटा अपडेट में आ रहा है"
    override val language = "भाषा"
    override val profile = "प्रोफाइल"
    override val exportCsv = "CSV निर्यात करें"
    override val privacy = "गोपनीयता"
    override val version = "संस्करण"
    override val checkUpdates = "अपडेट के लिए जांचें"
    override val back = "वापस"
    override val cancel = "रद्द करें"
    override val delete = "हटाएं"
    override val yes = "हां"
    override val no = "नहीं"
    override val noExpensesYet = "अभी तक कोई खर्च नहीं"
    override val noDrafts = "कोई ड्राफ्ट नहीं"
    override val settings = "सेटिंग्स"
    override val home = "होम"
    override val insights = "इनसाइट्स"
    override val selectCategory = "श्रेणी चुनें"
    override val expenseSaved = "खर्च सहेजा गया"
    override val draftConfirmed = "ड्राफ्ट की पुष्टि हो गई"
    override val draftDiscarded = "ड्राफ्ट निरस्त किया गया"
    override val csvExported = "CSV निर्यात किया गया"
    override val noUpdates = "कोई अपडेट उपलब्ध नहीं"
    override val updateAvailable = "अपडेट उपलब्ध है"
    override val invalidCode = "अमान्य सक्रियण कोड"
    override val activatedSuccess = "सफलतापूर्वक सक्रिय किया गया"
    override val skip = "छोड़ें"
    override val english = "English"
    override val hindi = "हिंदी"
    override val tamil = "Tamil"
    override val telugu = "Telugu"
    override val sourceManual = "मैनुअल"
    override val sourceSms = "SMS"
    override val sourceNotification = "सूचना"
    override val sourceVoice = "आवाज"
    override val needsReviewFilter = "समीक्षा आवश्यक"
    override val saveAsRule = "इस विक्रेता के लिए नियम सहेजें"
    override val applyToSimilar = "पिछले समान लेनदेन पर लागू करें"
    override val backupEncrypted = "बैकअप करें (एन्क्रिप्टेड)"
    override val restoreBackup = "बैकअप पुनर्स्थापित करें"
    override val exportJson = "JSON निर्यात करें"
    override val keepSyncRunning = "पृष्ठभूमि में सिंक चालू रखें"
    override val smsNotGranted = "SMS अनुमति नहीं मिली — आप मैन्युअल रूप से खर्च जोड़ सकते हैं या सूचना पहुंच सक्षम कर सकते हैं"
}

object TaStrings : AppStrings {
    override val appName = "KharchAI"
    override val welcome = "KharchAI-க்கு வரவேற்கிறோம்"
    override val getStarted = "தொடங்குங்கள்"
    override val createProfile = "உங்கள் சுயவிவரத்தை உருவாக்கவும்"
    override val nameLabel = "பெயர்"
    override val pinLabel = "PIN"
    override val optional = "விருப்பமானது"
    override val continueText = "தொடரவும்"
    override val enterCode = "செயலாக்க குறியீட்டை உள்ளிடவும்"
    override val activate = "செயல்படுத்தவும்"
    override val activationHint = "குறியீடு KHARCHAI- என தொடங்கும்"
    override val monthTotal = "இந்த மாதம்"
    override val categoryBreakdown = "வகைகள்"
    override val unusualAlerts = "வழக்கமில்லா செலவு"
    override val forecast = "அடுத்த மாத கணிப்பு"
    override val addExpense = "செலவைச் சேர்க்க"
    override val amount = "தொகை"
    override val category = "வகை"
    override val note = "குறிப்பு"
    override val save = "சேமி"
    override val drafts = "வரைவுகள்"
    override val confirm = "உறுதிப்படுத்து"
    override val edit = "திருத்து"
    override val discard = "நிராகரி"
    override val subscriptions = "சந்தாக்கள்"
    override val askAi = "AI-கிடம் கேள்"
    override val aiExplanation = "Qwen மாதிரி, ~400-500 MB, ஒருமுறை பதிவிறக்கம், பின்னர் முழுமையாக ஆஃப்லைன்"
    override val downloadModel = "உள்ளூர் AI மாதிரியைப் பதிவிறக்கு"
    override val comingSoon = "பீட்டா புதுப்பிப்பில் வருகிறது"
    override val language = "மொழி"
    override val profile = "சுயவிவரம்"
    override val exportCsv = "CSV ஏற்றுமதி"
    override val privacy = "தனியுரிமை"
    override val version = "பதிப்பு"
    override val checkUpdates = "புதுப்பிப்புகளைச் சரிபார்"
    override val back = "பின்செல்"
    override val cancel = "ரத்து செய்"
    override val delete = "அழி"
    override val yes = "ஆம்"
    override val no = "இல்லை"
    override val noExpensesYet = "இதுவரை செலவுகள் இல்லை"
    override val noDrafts = "வரைவுகள் இல்லை"
    override val settings = "அமைப்புகள்"
    override val home = "முகப்பு"
    override val insights = "நுண்ணறிவுகள்"
    override val selectCategory = "வகையைத் தேர்ந்தெடு"
    override val expenseSaved = "செலவு சேமிக்கப்பட்டது"
    override val draftConfirmed = "வரைவு உறுதிப்படுத்தப்பட்டது"
    override val draftDiscarded = "வரைவு நிராகரிக்கப்பட்டது"
    override val csvExported = "CSV ஏற்றுமதி செய்யப்பட்டது"
    override val noUpdates = "புதுப்பிப்புகள் இல்லை"
    override val updateAvailable = "புதுப்பிப்பு கிடைக்கிறது"
    override val invalidCode = "தவறான செயலாக்க குறியீடு"
    override val activatedSuccess = "வெற்றிகரமாக செயல்படுத்தப்பட்டது"
    override val skip = "தவிர்"
    override val english = "English"
    override val hindi = "Hindi"
    override val tamil = "தமிழ்"
    override val telugu = "Telugu"
    override val sourceManual = "கைமுறை"
    override val sourceSms = "SMS"
    override val sourceNotification = "அறிவிப்பு"
    override val sourceVoice = "குரல்"
    override val needsReviewFilter = "மதிப்பாய்வு தேவை"
    override val saveAsRule = "இந்த வணிகருக்கான விதியைச் சேமிக்கவும்"
    override val applyToSimilar = "இதே போன்ற முந்தைய பரிவர்த்தனைகளுக்கு பொருந்தும்"
    override val backupEncrypted = "காப்புப்பிரதி (குறியாக்கம்)"
    override val restoreBackup = "காப்புப்பிரதியை மீட்டெடு"
    override val exportJson = "JSON ஏற்றுமதி"
    override val keepSyncRunning = "பின்னணியில் ஒத்திசைவை இயக்கு"
    override val smsNotGranted = "SMS அணுகல் வழங்கப்படவில்லை — நீங்கள் கைமுறையாக செலவுகளைச் சேர்க்கலாம் அல்லது அறிவிப்பு அணுகலை இயக்கலாம்"
}

object TeStrings : AppStrings {
    override val appName = "KharchAI"
    override val welcome = "KharchAI కి స్వాగతం"
    override val getStarted = "ప్రారంభించండి"
    override val createProfile = "మీ ప్రొఫైల్ సృష్టించండి"
    override val nameLabel = "పేరు"
    override val pinLabel = "PIN"
    override val optional = "ఐచ్ఛికం"
    override val continueText = "కొనసాగించండి"
    override val enterCode = "ఆక్టివేషన్ కోడ్ నమోదు చేయండి"
    override val activate = "ఆక్టివేట్ చేయండి"
    override val activationHint = "కోడ్ KHARCHAI- తో ప్రారంభమవుతుంది"
    override val monthTotal = "ఈ నెల"
    override val categoryBreakdown = "వర్గాలు"
    override val unusualAlerts = "అసాధారణ ఖర్చు"
    override val forecast = "మరుసటి నెల అంచనా"
    override val addExpense = "ఖర్చు జోడించండి"
    override val amount = "మొత్తం"
    override val category = "వర్గం"
    override val note = "గమనిక"
    override val save = "సేవ్ చేయండి"
    override val drafts = "డ్రాఫ్ట్లు"
    override val confirm = "నిర్ధారించండి"
    override val edit = "సవరించండి"
    override val discard = "విస్మరించండి"
    override val subscriptions = "సభ్యత్వాలు"
    override val askAi = "AI ను అడగండి"
    override val aiExplanation = "Qwen మోడల్, ~400-500 MB, ఒక్కసారి డౌన్‌లోడ్, తర్వాత పూర్తిగా ఆఫ్‌లైన్"
    override val downloadModel = "స్థానిక AI మోడల్ డౌన్‌లోడ్ చేయండి"
    override val comingSoon = "బీటా అప్‌డేట్‌లో వస్తోంది"
    override val language = "భాష"
    override val profile = "ప్రొఫైల్"
    override val exportCsv = "CSV ఎక్స్‌పోర్ట్ చేయండి"
    override val privacy = "గోప్యత"
    override val version = "వర్షన్"
    override val checkUpdates = "అప్‌డేట్ల కోసం తనిఖీ చేయండి"
    override val back = "వెనుకకు"
    override val cancel = "రద్దు చేయండి"
    override val delete = "తొలగించండి"
    override val yes = "అవును"
    override val no = "కాదు"
    override val noExpensesYet = "ఇంకా ఖర్చులు లేవు"
    override val noDrafts = "డ్రాఫ్ట్లు లేవు"
    override val settings = "సెట్టింగ్స్"
    override val home = "హోమ్"
    override val insights = "ఇన్‌సైట్స్"
    override val selectCategory = "వర్గం ఎంచుకోండి"
    override val expenseSaved = "ఖర్చు సేవ్ చేయబడింది"
    override val draftConfirmed = "డ్రాఫ్ట్ నిర్ధారించబడింది"
    override val draftDiscarded = "డ్రాఫ్ట్ విస్మరించబడింది"
    override val csvExported = "CSV ఎక్స్‌పోర్ట్ చేయబడింది"
    override val noUpdates = "అప్‌డేట్లు అందుబాటులో లేవు"
    override val updateAvailable = "అప్‌డేట్ అందుబాటులో ఉంది"
    override val invalidCode = "చెల్లని ఆక్టివేషన్ కోడ్"
    override val activatedSuccess = "విజయవంతంగా ఆక్టివేట్ చేయబడింది"
    override val skip = "దాటవేయి"
    override val english = "English"
    override val hindi = "Hindi"
    override val tamil = "Tamil"
    override val telugu = "తెలుగు"
    override val sourceManual = "మాన్యువల్"
    override val sourceSms = "SMS"
    override val sourceNotification = "నోటిఫికేషన్"
    override val sourceVoice = "వాయిస్"
    override val needsReviewFilter = "సమీక్ష అవసరం"
    override val saveAsRule = "ఈ వ్యాపారి కోసం నియమాన్ని సేవ్ చేయండి"
    override val applyToSimilar = "ఇదే విధమైన గత లావాదేవీలకు వర్తింపజేయండి"
    override val backupEncrypted = "బ్యాకప్ (ఎన్క్రిప్టెడ్)"
    override val restoreBackup = "బ్యాకప్ పునరుద్ధరించండి"
    override val exportJson = "JSON ఎక్స్‌పోర్ట్ చేయండి"
    override val keepSyncRunning = "నేపథ్యంలో సింక్ నడుపు"
    override val smsNotGranted = "SMS యాక్సెస్ ఇవ్వలేదు — మీరు మాన్యువల్‌గా ఖర్చులు జోడించవచ్చు లేదా నోటిఫికేషన్ యాక్సెస్ ఎనేబుల్ చేయవచ్చు"
}

fun appStringsForLanguageCode(code: String): AppStrings = when (code) {
    "hi" -> HiStrings
    "ta" -> TaStrings
    "te" -> TeStrings
    else -> EnStrings
}
