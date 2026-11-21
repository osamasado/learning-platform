import type { Locale } from "./locales";

const en = {
  "brand": "Learning Platform",
  "nav.main": "Main navigation",
  "nav.home": "Home",
  "nav.courses": "Courses",
  "nav.news": "News",
  "nav.trial": "Book a Trial",
  "nav.contact": "Contact",
  "nav.language": "Language",
  "nav.login": "Log in",
  "a11y.skipToContent": "Skip to main content",
  "nav.menuOpen": "Open menu",
  "nav.menuClose": "Close menu",
  "theme.toDark": "Switch to dark theme",
  "theme.toLight": "Switch to light theme",
  "footer.text": "© {year} Learning Platform. Demo build.",
  "common.error": "Something went wrong. Please try again.",

  "home.title": "Learn a language with a real teacher, on your schedule",
  "home.intro":
    "Live, small-group and private lessons in Arabic, English, and German — taught by teachers who make each lesson count.",
  "home.ctaTrial": "Book a free trial lesson",
  "home.ctaCourses": "Browse courses",
  "home.coursesTitle": "Our courses",
  "home.coursesAll": "View all courses",
  "courses.view": "View course",
  "home.benefitsTitle": "Why learn with us",
  "home.benefit1Title": "Experienced teachers",
  "home.benefit1Text": "Lessons led by teachers who specialise in teaching languages.",
  "home.benefit2Title": "Flexible online learning",
  "home.benefit2Text": "Live lessons that fit your schedule, from anywhere.",
  "home.benefit3Title": "Small learning groups",
  "home.benefit3Text": "Few learners per group, so everyone gets real attention.",
  "home.benefit4Title": "Structured progress",
  "home.benefit4Text": "A clear path from lesson to lesson, with assignments and feedback.",
  "home.bandTitle": "Try a lesson before you decide",
  "home.bandText": "Book a free trial lesson and meet your teacher and teaching style.",
  "footer.about": "Live language lessons in Arabic, English and German.",
  "footer.links": "Links",

  "courses.title": "Courses",
  "courses.loading": "Loading courses…",
  "courses.empty": "No courses are published yet. Check back soon.",
  "courses.level": "Level",
  "courses.language": "Language",
  "courses.duration": "Duration",
  "courses.loadingOne": "Loading course…",
  "courses.syllabus": "What you'll cover",
  "courses.ctaTrial": "Book a free trial for this course",
  "level.beginner": "Beginner",
  "level.intermediate": "Intermediate",
  "level.advanced": "Advanced",

  "articles.title": "News",
  "articles.loading": "Loading news…",
  "articles.empty": "No news posted yet. Check back soon.",
  "articles.loadingOne": "Loading article…",

  "form.fullName": "Full name",
  "form.email": "Email",
  "form.message": "Message",
  "form.sending": "Sending…",

  "contact.title": "Contact us",
  "contact.send": "Send message",
  "contact.successTitle": "Message sent",
  "contact.successText": "Thanks for reaching out — we'll reply by email soon.",

  "trial.title": "Book a free trial lesson",
  "trial.course": "Course you're interested in",
  "trial.selectCourse": "Select a course",
  "trial.message": "Anything we should know? (optional)",
  "trial.submit": "Request trial lesson",
  "trial.successTitle": "Trial lesson requested",
  "trial.successText":
    "Thanks! We received your request and a teacher will reach out to schedule your free trial lesson.",

  "login.title": "Log in",
  "meta.courses": "Browse our Arabic, English and German courses: levels, duration and syllabus for each.",
  "meta.articles": "News and updates from the Learning Platform.",
  "meta.contact": "Get in touch with the Learning Platform team. We reply by email.",
  "meta.trial": "Request a free trial lesson and a teacher will contact you to schedule it.",
  "login.password": "Password",
  "login.submit": "Log in",
  "login.submitting": "Logging in…",
} as const;

export type MessageKey = keyof typeof en;
type Messages = Record<MessageKey, string>;

/** CLDR plural forms; `other` is required, the rest only where the language distinguishes them. */
export interface PluralForms {
  zero?: string;
  one?: string;
  two?: string;
  few?: string;
  many?: string;
  other: string;
}

export type PluralName = "weeks";

export interface Dictionary {
  messages: Messages;
  plurals: Record<PluralName, PluralForms>;
}

const ar: Dictionary = {
  messages: {
    "brand": "منصة التعلّم",
    "nav.main": "التنقل الرئيسي",
    "nav.home": "الرئيسية",
    "nav.courses": "الدورات",
    "nav.news": "الأخبار",
    "nav.trial": "احجز درسًا تجريبيًا",
    "nav.contact": "اتصل بنا",
    "nav.language": "اللغة",
    "nav.login": "تسجيل الدخول",
    "a11y.skipToContent": "تخطَّ إلى المحتوى الرئيسي",
    "nav.menuOpen": "فتح القائمة",
    "nav.menuClose": "إغلاق القائمة",
    "theme.toDark": "التبديل إلى المظهر الداكن",
    "theme.toLight": "التبديل إلى المظهر الفاتح",
    "footer.text": "© {year} منصة التعلّم. نسخة تجريبية.",
    "common.error": "حدث خطأ ما. يُرجى المحاولة مرة أخرى.",

    "home.title": "تعلّم لغة مع معلّم حقيقي، في الوقت الذي يناسبك",
    "home.intro":
      "دروس مباشرة في مجموعات صغيرة أو فردية بالعربية والإنجليزية والألمانية — يقدمها معلمون يجعلون كل درس ذا قيمة.",
    "home.ctaTrial": "احجز درسًا تجريبيًا مجانيًا",
    "home.ctaCourses": "تصفّح الدورات",
    "home.coursesTitle": "دوراتنا",
    "home.coursesAll": "عرض جميع الدورات",
    "courses.view": "عرض الدورة",
    "home.benefitsTitle": "لماذا تتعلّم معنا",
    "home.benefit1Title": "معلمون ذوو خبرة",
    "home.benefit1Text": "دروس يقودها معلمون متخصصون في تعليم اللغات.",
    "home.benefit2Title": "تعلّم مرن عبر الإنترنت",
    "home.benefit2Text": "دروس مباشرة تناسب جدولك، من أي مكان.",
    "home.benefit3Title": "مجموعات تعلّم صغيرة",
    "home.benefit3Text": "عدد قليل من المتعلّمين في كل مجموعة ليحصل كل واحد على اهتمام حقيقي.",
    "home.benefit4Title": "تقدّم منظّم",
    "home.benefit4Text": "مسار واضح من درس إلى درس، مع واجبات وتغذية راجعة.",
    "home.bandTitle": "جرّب درسًا قبل أن تقرّر",
    "home.bandText": "احجز درسًا تجريبيًا مجانيًا وتعرّف على معلّمك وأسلوب التدريس.",
    "footer.about": "دروس لغة مباشرة بالعربية والإنجليزية والألمانية.",
    "footer.links": "روابط",

    "courses.title": "الدورات",
    "courses.loading": "جارٍ تحميل الدورات…",
    "courses.empty": "لا توجد دورات منشورة بعد. عاود الزيارة قريبًا.",
    "courses.level": "المستوى",
    "courses.language": "اللغة",
    "courses.duration": "المدة",
    "courses.loadingOne": "جارٍ تحميل الدورة…",
    "courses.syllabus": "ما ستتعلمه",
    "courses.ctaTrial": "احجز درسًا تجريبيًا مجانيًا لهذه الدورة",
    "level.beginner": "مبتدئ",
    "level.intermediate": "متوسط",
    "level.advanced": "متقدم",

    "articles.title": "الأخبار",
    "articles.loading": "جارٍ تحميل الأخبار…",
    "articles.empty": "لا توجد أخبار منشورة بعد. عاود الزيارة قريبًا.",
    "articles.loadingOne": "جارٍ تحميل المقال…",

    "form.fullName": "الاسم الكامل",
    "form.email": "البريد الإلكتروني",
    "form.message": "الرسالة",
    "form.sending": "جارٍ الإرسال…",

    "contact.title": "اتصل بنا",
    "contact.send": "إرسال الرسالة",
    "contact.successTitle": "تم إرسال الرسالة",
    "contact.successText": "شكرًا لتواصلك معنا — سنردّ عليك عبر البريد الإلكتروني قريبًا.",

    "trial.title": "احجز درسًا تجريبيًا مجانيًا",
    "trial.course": "الدورة التي تهمّك",
    "trial.selectCourse": "اختر دورة",
    "trial.message": "هل هناك ما يجب أن نعرفه؟ (اختياري)",
    "trial.submit": "اطلب درسًا تجريبيًا",
    "trial.successTitle": "تم طلب الدرس التجريبي",
    "trial.successText": "شكرًا! استلمنا طلبك وسيتواصل معك أحد المعلمين لتحديد موعد درسك التجريبي المجاني.",

    "login.title": "تسجيل الدخول",
    "meta.courses": "تصفّح دوراتنا في العربية والإنجليزية والألمانية: المستوى والمدة والمنهج لكل دورة.",
    "meta.articles": "أخبار وتحديثات من منصة التعلّم.",
    "meta.contact": "تواصل مع فريق منصة التعلّم. نرد عليك عبر البريد الإلكتروني.",
    "meta.trial": "اطلب درسًا تجريبيًا مجانيًا وسيتواصل معك معلّم لتحديد الموعد.",
    "login.password": "كلمة المرور",
    "login.submit": "تسجيل الدخول",
    "login.submitting": "جارٍ تسجيل الدخول…",
  },
  plurals: {
    weeks: {
      zero: "{count} أسبوع",
      one: "أسبوع واحد",
      two: "أسبوعان",
      few: "{count} أسابيع",
      many: "{count} أسبوعًا",
      other: "{count} أسبوع",
    },
  },
};

const de: Dictionary = {
  messages: {
    "brand": "Lernplattform",
    "nav.main": "Hauptnavigation",
    "nav.home": "Start",
    "nav.courses": "Kurse",
    "nav.news": "Neuigkeiten",
    "nav.trial": "Probestunde buchen",
    "nav.contact": "Kontakt",
    "nav.language": "Sprache",
    "nav.login": "Anmelden",
    "a11y.skipToContent": "Zum Hauptinhalt springen",
    "nav.menuOpen": "Menü öffnen",
    "nav.menuClose": "Menü schließen",
    "theme.toDark": "Zum dunklen Design wechseln",
    "theme.toLight": "Zum hellen Design wechseln",
    "footer.text": "© {year} Lernplattform. Demoversion.",
    "common.error": "Etwas ist schiefgelaufen. Bitte versuchen Sie es erneut.",

    "home.title": "Lernen Sie eine Sprache mit echten Lehrkräften – nach Ihrem Zeitplan",
    "home.intro":
      "Live-Unterricht in Kleingruppen oder einzeln auf Arabisch, Englisch und Deutsch – von Lehrkräften, die jede Stunde zählen lassen.",
    "home.ctaTrial": "Kostenlose Probestunde buchen",
    "home.ctaCourses": "Kurse ansehen",
    "home.coursesTitle": "Unsere Kurse",
    "home.coursesAll": "Alle Kurse ansehen",
    "courses.view": "Kurs ansehen",
    "home.benefitsTitle": "Warum bei uns lernen",
    "home.benefit1Title": "Erfahrene Lehrkräfte",
    "home.benefit1Text": "Unterricht von Lehrkräften, die auf Sprachvermittlung spezialisiert sind.",
    "home.benefit2Title": "Flexibel online lernen",
    "home.benefit2Text": "Live-Unterricht, der zu Ihrem Zeitplan passt – von überall.",
    "home.benefit3Title": "Kleine Lerngruppen",
    "home.benefit3Text": "Wenige Teilnehmende pro Gruppe, damit alle echte Aufmerksamkeit bekommen.",
    "home.benefit4Title": "Strukturierter Fortschritt",
    "home.benefit4Text": "Ein klarer Weg von Lektion zu Lektion, mit Aufgaben und Feedback.",
    "home.bandTitle": "Erst ausprobieren, dann entscheiden",
    "home.bandText": "Buchen Sie eine kostenlose Probestunde und lernen Sie Lehrkraft und Unterrichtsstil kennen.",
    "footer.about": "Live-Sprachunterricht auf Arabisch, Englisch und Deutsch.",
    "footer.links": "Links",

    "courses.title": "Kurse",
    "courses.loading": "Kurse werden geladen …",
    "courses.empty": "Es sind noch keine Kurse veröffentlicht. Schauen Sie bald wieder vorbei.",
    "courses.level": "Niveau",
    "courses.language": "Sprache",
    "courses.duration": "Dauer",
    "courses.loadingOne": "Kurs wird geladen …",
    "courses.syllabus": "Das lernen Sie",
    "courses.ctaTrial": "Kostenlose Probestunde für diesen Kurs buchen",
    "level.beginner": "Anfänger",
    "level.intermediate": "Mittelstufe",
    "level.advanced": "Fortgeschritten",

    "articles.title": "Neuigkeiten",
    "articles.loading": "Neuigkeiten werden geladen …",
    "articles.empty": "Es gibt noch keine Neuigkeiten. Schauen Sie bald wieder vorbei.",
    "articles.loadingOne": "Artikel wird geladen …",

    "form.fullName": "Vollständiger Name",
    "form.email": "E-Mail",
    "form.message": "Nachricht",
    "form.sending": "Wird gesendet …",

    "contact.title": "Kontakt",
    "contact.send": "Nachricht senden",
    "contact.successTitle": "Nachricht gesendet",
    "contact.successText": "Danke für Ihre Nachricht – wir antworten Ihnen bald per E-Mail.",

    "trial.title": "Kostenlose Probestunde buchen",
    "trial.course": "Kurs, der Sie interessiert",
    "trial.selectCourse": "Kurs auswählen",
    "trial.message": "Gibt es etwas, das wir wissen sollten? (optional)",
    "trial.submit": "Probestunde anfragen",
    "trial.successTitle": "Probestunde angefragt",
    "trial.successText":
      "Danke! Wir haben Ihre Anfrage erhalten und eine Lehrkraft meldet sich, um Ihre kostenlose Probestunde zu vereinbaren.",

    "login.title": "Anmelden",
    "meta.courses": "Entdecken Sie unsere Arabisch-, Englisch- und Deutschkurse: Niveau, Dauer und Lehrplan im Überblick.",
    "meta.articles": "Neuigkeiten und Updates der Lernplattform.",
    "meta.contact": "Nehmen Sie Kontakt mit dem Team der Lernplattform auf. Wir antworten per E-Mail.",
    "meta.trial": "Fordern Sie eine kostenlose Probestunde an – eine Lehrkraft meldet sich zur Terminabsprache.",
    "login.password": "Passwort",
    "login.submit": "Anmelden",
    "login.submitting": "Anmeldung läuft …",
  },
  plurals: {
    weeks: { one: "1 Woche", other: "{count} Wochen" },
  },
};

const english: Dictionary = {
  messages: en,
  plurals: { weeks: { one: "1 week", other: "{count} weeks" } },
};

export const DICTIONARIES: Record<Locale, Dictionary> = { en: english, ar, de };
