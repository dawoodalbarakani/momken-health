import { useEffect, useState, ViewTransition } from 'react';
import { Activity, ArrowLeft, ArrowRight, ArrowUpRight, CalendarDays, Check, ChevronDown, ClipboardList, HeartPulse, Languages, Menu, ShieldCheck, Sparkles, Wifi, X } from 'lucide-react';
import { getCopy, type Locale } from './content';
import { runLocaleTransition } from './transitions';
import './App.css';

const icons={clipboard:ClipboardList,activity:Activity,calendar:CalendarDays,shield:ShieldCheck,languages:Languages,wifi:Wifi};
function App(){
 const [locale,setLocale]=useState<Locale>('ar');
 const [menuOpen,setMenuOpen]=useState(false);
 const copy=getCopy(locale),isArabic=locale==='ar',Arrow=isArabic?ArrowLeft:ArrowRight;
 useEffect(()=>{document.documentElement.lang=copy.language;document.documentElement.dir=copy.direction;},[copy.language,copy.direction]);
 const scrollTo=(id:string)=>{document.getElementById(id)?.scrollIntoView({behavior:'smooth'});setMenuOpen(false);};
 return <main lang={copy.language} dir={copy.direction}>
  <ViewTransition update={{ 'locale-change': 'locale-update', default: 'none' }} default="none">
<header className="site-header">
   <a className="brand" href="#home" aria-label="Momken Health home"><span className="brand-mark"><HeartPulse size={23}/></span><span className="brand-name">momken<span>health</span></span></a>
   <nav id="primary-navigation" className={menuOpen?'main-nav open':'main-nav'} aria-label={isArabic?'التنقل الرئيسي':'Main navigation'}>
    {copy.navigation.map((item,index)=><button key={item} onClick={()=>scrollTo(['home','features','how-it-works','privacy'][index])}>{item}</button>)}
    <a className="nav-mobile-cta" href="#get-started">{copy.primaryCta}</a>
   </nav>
   <div className="header-actions">
    <button className="language-toggle" onClick={()=>runLocaleTransition(()=>setLocale(isArabic?'en':'ar'))} aria-label={isArabic?'Switch to English':'التبديل إلى العربية'}><Languages size={17}/><span>{isArabic?'EN':'عربي'}</span></button>
    <button className="menu-toggle" type="button" onClick={()=>setMenuOpen(!menuOpen)} aria-controls="primary-navigation" aria-expanded={menuOpen} aria-label={menuOpen?'Close menu':'Open menu'}>{menuOpen?<X size={22}/>:<Menu size={22}/>}</button>
   </div>
  </header>
</ViewTransition>
  <ViewTransition update={{ 'locale-change': 'locale-update', default: 'none' }} default="none">
<section className="hero section-wrap" id="home">
   <div className="hero-copy"><div className="eyebrow"><span className="eyebrow-dot"/>{copy.eyebrow}</div>
    <h1>{copy.heroTitle}</h1><p className="hero-description">{copy.heroDescription}</p>
    <div className="hero-actions"><a className="button button-primary" href="#get-started">{copy.primaryCta}<Arrow size={18}/></a><button className="button button-quiet" onClick={()=>scrollTo('features')}>{copy.secondaryCta}<Arrow size={17}/></button></div>
    <div className="trust-note"><ShieldCheck size={18}/><span>{copy.trustNote}</span></div>
   </div>
   <div className="hero-visual" aria-label={copy.previewLabel}>
    <div className="visual-orbit orbit-one"/><div className="visual-orbit orbit-two"/>
    <div className="floating-chip chip-top"><span className="chip-icon"><HeartPulse size={17}/></span><span>{copy.records}</span></div>
    <div className="phone-shell"><div className="phone-screen">
     <div className="phone-status"><span>9:41</span><span className="status-pips">● ● ▰</span></div>
     <div className="phone-brand"><span className="mini-mark"><HeartPulse size={15}/></span><span>momken health</span><span className="profile-dot">م</span></div>
     <div className="phone-welcome"><span>{copy.today}</span><h3>{copy.previewGreeting}</h3><p>{copy.previewSub}</p></div>
     <div className="health-highlight"><div className="highlight-icon"><HeartPulse size={21}/></div><div><small>{copy.previewLabel}</small><strong>{copy.records}</strong></div><ArrowUpRight size={17} className="highlight-arrow"/></div>
     <div className="phone-section-title">{isArabic?'مساحتك الصحية':'Your health space'}</div>
     <div className="phone-list-item"><span className="phone-list-icon mint"><ClipboardList size={17}/></span><span><b>{copy.records}</b><small>{copy.recordsValue}</small></span><ChevronDown size={15}/></div>
     <div className="phone-list-item"><span className="phone-list-icon peach"><Activity size={17}/></span><span><b>{copy.activity}</b><small>{copy.activityValue}</small></span><ChevronDown size={15}/></div>
     <div className="phone-list-item"><span className="phone-list-icon blue"><CalendarDays size={17}/></span><span><b>{copy.appointments}</b><small>{copy.appointmentsValue}</small></span><ChevronDown size={15}/></div>
     <div className="phone-bottom-nav"><span className="active"><HeartPulse size={17}/></span><span><ClipboardList size={17}/></span><span><Activity size={17}/></span><span><Menu size={17}/></span></div>
    </div></div>
    <div className="floating-chip chip-bottom"><span className="secure-icon"><ShieldCheck size={17}/></span><span>{isArabic?'خصوصيتك أولاً':'Privacy first'}</span></div>
    <div className="visual-caption"><Sparkles size={15}/>{isArabic?'مساحة واحدة لصحتك وعافيتك':'One space for your health & wellbeing'}</div>
   </div>
  </section>
</ViewTransition>
  <ViewTransition update={{ 'locale-change': 'locale-update', default: 'none' }} default="none">
<section className="features-section" id="features"><div className="section-wrap">
   <div className="section-heading"><span className="section-kicker">{copy.featuresEyebrow}</span><h2>{copy.featuresTitle}</h2><p>{copy.featuresDescription}</p></div>
   <div className="features-grid">{copy.features.map((feature,index)=>{const Icon=icons[feature.icon as keyof typeof icons];return <article className="feature-card" key={feature.title}><div className={'feature-icon feature-icon-'+(index+1)}><Icon size={22}/></div><h3>{feature.title}</h3><p>{feature.description}</p><span className="feature-number">0{index+1}</span></article>;})}</div>
  </div></section>
</ViewTransition>
  <ViewTransition update={{ 'locale-change': 'locale-update', default: 'none' }} default="none">
<section className="how-section section-wrap" id="how-it-works">
   <div className="how-intro"><span className="section-kicker">{copy.howEyebrow}</span><h2>{copy.howTitle}</h2><p>{isArabic?'تجربة واضحة تساعدك على البدء، خطوة بعد خطوة.':'A considered experience that helps you get started, one step at a time.'}</p><a className="text-link" href="#get-started">{copy.closingCta}<Arrow size={17}/></a></div>
   <div className="steps-list">{copy.steps.map((step,index)=><article className="step-item" key={step.number}><span className="step-number">{step.number}</span><div><h3>{step.title}</h3><p>{step.description}</p></div>{index<2&&<span className="step-connector"/>}</article>)}</div>
  </section>
</ViewTransition>
  <ViewTransition update={{ 'locale-change': 'locale-update', default: 'none' }} default="none">
<section className="privacy-section" id="privacy"><div className="section-wrap privacy-layout">
   <div className="privacy-art"><div className="privacy-ring ring-a"/><div className="privacy-ring ring-b"/><div className="privacy-shield"><ShieldCheck size={66}/></div><div className="privacy-stamp"><Check size={16}/>{isArabic?'تحكم وشفافية':'Control & clarity'}</div></div>
   <div className="privacy-copy"><span className="section-kicker">{copy.privacyEyebrow}</span><h2>{copy.privacyTitle}</h2><p>{copy.privacyDescription}</p><ul>{copy.privacyPoints.map(point=><li key={point}><Check size={17}/>{point}</li>)}</ul><a className="text-link" href="#privacy">{copy.privacyLink}<Arrow size={17}/></a></div>
  </div></section>
</ViewTransition>
  <ViewTransition update={{ 'locale-change': 'locale-update', default: 'none' }} default="none">
<section className="closing-section section-wrap" id="get-started"><div className="closing-card">
   <div className="closing-decoration decoration-one"/><div className="closing-decoration decoration-two"/>
   <div className="closing-content"><span className="closing-kicker">{isArabic?'Momken Health':'A healthier perspective'}</span><h2>{copy.closingTitle}</h2><p>{copy.closingDescription}</p><a className="button button-light" href="#features">{copy.closingCta}<Arrow size={18}/></a></div>
   <div className="closing-symbol"><HeartPulse size={82}/></div>
  </div><p className="medical-disclaimer">{copy.disclaimer}</p></section>
</ViewTransition>
  <ViewTransition update={{ 'locale-change': 'locale-update', default: 'none' }} default="none">
<footer className="site-footer section-wrap"><div className="footer-top">
   <a className="brand footer-brand" href="#home"><span className="brand-mark"><HeartPulse size={23}/></span><span className="brand-name">momken<span>health</span></span></a><p>{copy.footerTagline}</p>
   <div className="footer-links">{copy.footerLinks.map((link,index)=><a href={index===0?'#privacy':index===1?'#get-started':'#home'} key={link}>{link}</a>)}</div>
  </div><div className="footer-bottom"><span>{copy.copyright}</span><span className="footer-location">{isArabic?'صُمم بعناية في اليمن':'Thoughtfully built in Yemen'}</span></div></footer>
</ViewTransition>
 </main>;
}
export default App;
