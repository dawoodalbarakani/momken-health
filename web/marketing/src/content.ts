export type Locale = 'ar' | 'en';
const content = {
 ar: {
  direction:'rtl' as const,language:'ar',navigation:['الرئيسية','المزايا','كيف يعمل','الخصوصية'],
  eyebrow:'صحتك، بصورة أوضح',heroTitle:'كل تفاصيل صحتك.\nفي مكان واحد.',
  heroDescription:'رفيقك الصحي الرقمي الذي يجمع سجلك الطبي ومعلوماتك الصحية ونشاطك اليومي، لتكون أقرب إلى فهم صحتك وإدارتها بثقة.',
  primaryCta:'اكتشف Momken Health',secondaryCta:'تعرّف على المزايا',trustNote:'خصوصيتك أولويتنا، وبياناتك تحت سيطرتك',
  previewLabel:'ملفك الصحي',previewGreeting:'مرحباً بك',previewSub:'نظرة منظمة على معلوماتك الصحية',
  records:'السجل الصحي',recordsValue:'ملفاتك ومعلوماتك الطبية',activity:'النشاط والعافية',activityValue:'تابع عاداتك وأهدافك',
  appointments:'مواعيدك',appointmentsValue:'كل ما يخص رعايتك في مكان واحد',today:'اليوم',
  featuresEyebrow:'صحتك تستحق الوضوح',featuresTitle:'صورة متكاملة، بتفاصيل تهمك',featuresDescription:'أدوات بسيطة تساعدك على تنظيم معلوماتك الصحية ومتابعة عافيتك، دون تعقيد.',
  features:[
   {icon:'clipboard',title:'سجل صحي شخصي',description:'احتفظ بمعلوماتك الطبية وقياساتك وحساسياتك وأدويتك ووثائقك في مساحة منظمة وخاصة.'},
   {icon:'activity',title:'النشاط والعافية',description:'تابع نشاطك ونومك وأهدافك الصحية، وافهم تقدمك من خلال معلومات واضحة ومحددة المصدر.'},
   {icon:'calendar',title:'تنظيم الرعاية',description:'نظّم مواعيدك وتذكيراتك ومعلومات الرعاية اليومية في تجربة واحدة سهلة الاستخدام.'},
   {icon:'shield',title:'خصوصية من البداية',description:'تحكم واضح في معلوماتك ومشاركتها، مع احترام موافقتك وحدود الوصول إلى بياناتك.'},
   {icon:'languages',title:'مصمم لك بلغتك',description:'تجربة عربية أولاً مع دعم كامل للإنجليزية واتجاه عرض يتكيف مع لغتك.'},
   {icon:'wifi',title:'مصمم لواقع الاتصال',description:'تجربة تراعي تفاوت الاتصال وتوضح لك متى تكون المعلومات متاحة أو تحتاج إلى اتصال.'}
  ],
  howEyebrow:'بخطوات بسيطة',howTitle:'ابدأ بتنظيم صحتك',steps:[
   {number:'01',title:'أنشئ ملفك الصحي',description:'ابدأ بمعلوماتك الأساسية وأضف ما ترغب في تنظيمه من بياناتك الصحية.'},
   {number:'02',title:'اجمع معلوماتك',description:'رتّب سجلاتك وقياساتك وأدويتك ومواعيدك في مكان واحد.'},
   {number:'03',title:'تابع ما يهمك',description:'ارجع إلى معلوماتك بسهولة وراقب نشاطك وعافيتك بمرور الوقت.'}
  ],
  privacyEyebrow:'الثقة أساس الرعاية',privacyTitle:'معلوماتك الصحية تخصك. دائماً.',
  privacyDescription:'نصمم Momken Health حول الخصوصية والشفافية والتحكم. لا تتم مشاركة معلوماتك الصحية لمجرد استخدامك للتطبيق، وتبقى الموافقة الواضحة أساس أي مشاركة مستقبلية.',
  privacyPoints:['تحكم في معلوماتك ومشاركتها','فصل واضح بين السجل الطبي والعافية','لا تشخيص آلي ولا وصفات علاجية'],
  privacyLink:'اقرأ مبادئ الخصوصية',closingTitle:'خطوة أوضح نحو عناية أفضل بصحتك.',
  closingDescription:'ابدأ بتنظيم معلوماتك الصحية، واجعل الصورة أوضح لك في كل يوم.',closingCta:'اكتشف المنصة',
  disclaimer:'Momken Health أداة لتنظيم المعلومات الصحية والعافية، ولا تحل محل استشارة الطبيب أو التشخيص أو العلاج.',
  footerTagline:'صحتك، بصورة أوضح.',footerLinks:['الخصوصية','تواصل معنا','عن Momken'],copyright:'© 2026 Momken Health. جميع الحقوق محفوظة.'
 },
 en: {
  direction:'ltr' as const,language:'en',navigation:['Home','Features','How it works','Privacy'],
  eyebrow:'A clearer view of your health',heroTitle:'Your health,\nall in one place.',
  heroDescription:'A thoughtful digital health companion that brings your medical record, personal health information and everyday wellbeing into one clear experience.',
  primaryCta:'Explore Momken Health',secondaryCta:'Discover the features',trustNote:'Your privacy comes first. Your information stays in your control.',
  previewLabel:'Your health profile',previewGreeting:'Welcome back',previewSub:'A clearer view of your health information',
  records:'Health records',recordsValue:'Your medical information, organized',activity:'Activity & wellbeing',activityValue:'Your habits and personal goals',
  appointments:'Your care',appointmentsValue:'Keep important details together',today:'Today',
  featuresEyebrow:'Clarity for your wellbeing',featuresTitle:'A more complete picture, made simple',featuresDescription:'Thoughtful tools to organize your health information and keep track of your wellbeing, without the complexity.',
  features:[
   {icon:'clipboard',title:'Your personal health record',description:'Keep medical information, measurements, allergies, medications and documents organized in one private space.'},
   {icon:'activity',title:'Activity & wellbeing',description:'Follow activity, sleep and personal goals with clear information and visible data sources.'},
   {icon:'calendar',title:'Care organization',description:'Keep appointments, reminders and everyday care details together in one simple experience.'},
   {icon:'shield',title:'Privacy by design',description:'Stay in control of your information and how it may be shared, with consent at the center.'},
   {icon:'languages',title:'Made for your language',description:'Arabic-first by design, with full English support and layouts that adapt to your language.'},
   {icon:'wifi',title:'Designed for real-world access',description:'An experience mindful of changing connectivity, with clear availability and connection states.'}
  ],
  howEyebrow:'A simple start',howTitle:'Make your health information easier to manage',steps:[
   {number:'01',title:'Create your profile',description:'Start with the basics and add the health information you want to organize.'},
   {number:'02',title:'Bring it together',description:'Keep records, measurements, medications and appointments in one place.'},
   {number:'03',title:'Stay informed',description:'Return to your information easily and follow your activity and wellbeing over time.'}
  ],
  privacyEyebrow:'Trust is at the heart of care',privacyTitle:'Your health information belongs to you.',
  privacyDescription:'Momken Health is being built around privacy, transparency and control. Your health information is not shared simply because you use the app. Clear consent is the foundation of any future sharing.',
  privacyPoints:['You control your information and sharing','Medical records and wellbeing stay distinct','No automated diagnosis or prescriptions'],
  privacyLink:'Explore our privacy principles',closingTitle:'A clearer step toward better-informed care.',
  closingDescription:'Organize your health information and make the bigger picture easier to see.',closingCta:'Explore the platform',
  disclaimer:'Momken Health helps organize health and wellbeing information. It does not replace professional medical advice, diagnosis or treatment.',
  footerTagline:'A clearer view of your health.',footerLinks:['Privacy','Contact','About Momken'],copyright:'© 2026 Momken Health. All rights reserved.'
 }
};
export function getCopy(locale:Locale){return content[locale];}
