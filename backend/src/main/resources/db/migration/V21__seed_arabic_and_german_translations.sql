-- Arabic and German translations for the content seeded in V3, so localized public pages have something
-- to show. Drafts for review by native speakers before any real launch.

INSERT INTO course_translations (course_id, locale, title, description) VALUES
    ('a3e95a9e-2f0a-4c9a-9a1d-5a1d9b8f0001', 'ar', 'العربية للمبتدئين',
     'ابدأ التحدث بالعربية الفصحى الحديثة من اليوم الأول مع التركيز على المحادثة الحقيقية.'),
    ('a3e95a9e-2f0a-4c9a-9a1d-5a1d9b8f0001', 'de', 'Arabisch für Anfänger',
     'Sprechen Sie von Anfang an modernes Hocharabisch – mit Fokus auf echte Gespräche.'),
    ('a3e95a9e-2f0a-4c9a-9a1d-5a1d9b8f0002', 'ar', 'الإنجليزية للأعمال',
     'طوّر لغتك الإنجليزية التي تحتاجها في الاجتماعات والرسائل الإلكترونية والعروض التقديمية في العمل.'),
    ('a3e95a9e-2f0a-4c9a-9a1d-5a1d9b8f0002', 'de', 'Business-Englisch',
     'Verbessern Sie das Englisch, das Sie für Meetings, E-Mails und Präsentationen im Beruf brauchen.'),
    ('a3e95a9e-2f0a-4c9a-9a1d-5a1d9b8f0003', 'ar', 'أساسيات الألمانية A1',
     'مسار منظّم للوصول إلى المستوى A1، متوافق مع امتحان معهد غوته.'),
    ('a3e95a9e-2f0a-4c9a-9a1d-5a1d9b8f0003', 'de', 'Deutsch A1 Grundlagen',
     'Ein strukturierter Weg zum Niveau A1, abgestimmt auf die Prüfung des Goethe-Instituts.');

INSERT INTO article_translations (article_id, locale, title, excerpt, body) VALUES
    ('b7c1a1e4-3d2b-4a6a-8c1a-9d2e3f4a0001', 'ar', 'يبدأ الفصل الدراسي الجديد في يناير',
     'التسجيل مفتوح الآن لفصلنا الدراسي في يناير في جميع اللغات.',
     'يسعدنا فتح باب التسجيل لفصل يناير. تتوفر الدروس بالعربية والإنجليزية والألمانية، من المستوى المبتدئ إلى المتقدم. '
     || 'عدد المقاعد محدود في كل مجموعة للحفاظ على صغر الفصول وتركيزها على المحادثة.'),
    ('b7c1a1e4-3d2b-4a6a-8c1a-9d2e3f4a0001', 'de', 'Neues Semester startet im Januar',
     'Die Anmeldung für unser Januar-Semester ist ab sofort in allen Sprachen geöffnet.',
     'Wir freuen uns, die Anmeldung für das Januar-Semester zu öffnen. Kurse gibt es in Arabisch, Englisch und '
     || 'Deutsch, vom Anfänger- bis zum fortgeschrittenen Niveau. Die Plätze pro Gruppe sind begrenzt, damit die '
     || 'Klassen klein und gesprächsorientiert bleiben.'),
    ('b7c1a1e4-3d2b-4a6a-8c1a-9d2e3f4a0002', 'ar', 'احجز درسًا تجريبيًا مجانيًا',
     'لست متأكدًا من الدورة الأنسب لك؟ احجز درسًا تجريبيًا مجانيًا مع أحد معلمينا.',
     'اختيار الدورة المناسبة قد يكون صعبًا. لذلك يمكن لكل طالب محتمل حجز درس تجريبي مجاني دون أي التزام '
     || 'مع أحد معلمينا قبل التسجيل.'),
    ('b7c1a1e4-3d2b-4a6a-8c1a-9d2e3f4a0002', 'de', 'Buchen Sie eine kostenlose Probestunde',
     'Sie sind unsicher, welcher Kurs zu Ihnen passt? Buchen Sie eine kostenlose Probestunde bei einer unserer Lehrkräfte.',
     'Den richtigen Kurs zu finden ist nicht leicht. Deshalb kann jede interessierte Person vor der Anmeldung '
     || 'eine kostenlose, unverbindliche Probestunde bei einer unserer Lehrkräfte buchen.');
