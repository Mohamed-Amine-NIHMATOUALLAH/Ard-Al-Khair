const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const project = path.resolve(__dirname,'..');
const out = path.join(project,'validation/standardisation/global');
const base = process.env.ARD_BASE_URL || 'http://localhost:4200';
const routes = JSON.parse(fs.readFileSync(path.join(project,'src/app/pages.ts'),'utf8').match(/readonly Page\[\] = (\[[\s\S]*?\n\]);/)[1]);
const sizes = [[320,568],[360,800],[390,844],[430,932],[768,1024],[1024,768],[1280,800],[1440,900],[1670,941],[1920,1080]];
const frame = page=>page.evaluate(()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve))));
async function ready(page,slug) {
 await page.locator('[data-page="'+slug+'"]').first().waitFor();
 await page.evaluate(async()=>{await document.fonts.ready; await Promise.allSettled([...document.images].map(i=>i.decode()));});
}
async function matrix(browser) {
 const results=[], errors=[];
 for(const lang of ['fr','en','ar']){
  const ctx=await browser.newContext({reducedMotion:'reduce'});
  await ctx.addInitScript(code=>localStorage.setItem('ard-al-khair.language',code),lang);
  const page=await ctx.newPage();
  page.on('pageerror',e=>errors.push([page.url(),lang,e.message]));
  page.on('console',e=>{if(e.type()==='error')errors.push([page.url(),lang,e.text()]);});
  for(const route of routes){
   await page.goto(base+'/'+route.slug);await ready(page,route.slug);
   for(const [width,height] of sizes){
    await page.setViewportSize({width,height});await frame(page);
    const data=await page.evaluate(()=>{
     const shell=document.querySelector('.business-layout'),side=shell.querySelector('aside'),header=shell.querySelector('header');
     return {overflow:document.documentElement.scrollWidth-innerWidth,sidebar:Math.round(side.getBoundingClientRect().width),header:Math.round(header.getBoundingClientRect().height),dir:getComputedStyle(shell).direction,broken:[...document.images].filter(i=>!i.naturalWidth&&i.currentSrc).map(i=>i.currentSrc),title:header.querySelector('strong')?.textContent};
    });
    results.push({route:route.slug,lang,width,height,...data});
    const name={390:'mobile',768:'tablet',1440:'desktop'}[width];
    if(lang==='fr'&&name){const folder=path.join(out,'captures',route.slug);fs.mkdirSync(folder,{recursive:true});await page.screenshot({path:path.join(folder,name+'.png'),animations:'disabled'});}
   }
  }
  await ctx.close();
 }
 const violations=results.filter(r=>r.overflow>1||r.broken.length||!r.title||r.dir!==(r.lang==='ar'?'rtl':'ltr')||r.sidebar!==(r.width<768?0:r.width<1024?72:256)||r.header!==(r.width<360?56:r.width<1024?64:72));
 fs.writeFileSync(path.join(out,'RESPONSIVE_MATRIX.csv'),['route,lang,width,height,overflow,sidebar,header,dir,broken',...results.map(r=>[r.route,r.lang,r.width,r.height,r.overflow,r.sidebar,r.header,r.dir,r.broken.length].join(','))].join('\n'));
 fs.writeFileSync(path.join(out,'GLOBAL_CHECKS.json'),JSON.stringify({measurements:results.length,errors,violations},null,2));
 assert.equal(violations.length+errors.length,0,'Consulter GLOBAL_CHECKS.json');
}
async function navigation(browser,width,height,label){
 const ctx=await browser.newContext({viewport:{width,height},recordVideo:{dir:path.join(out,'videos'),size:{width,height}}});
 const p=await ctx.newPage(),video=p.video();
 try {
 await p.goto(base+'/tableau-de-bord');await ready(p,'tableau-de-bord');
 const header=await p.locator('header.topbar').elementHandle(),side=await p.locator('aside.sidebar').elementHandle();
 const desktop=width>=1024;
 async function open(){if(!desktop){await p.locator('.nav-toggle').click();await p.locator('.drawer-shade').waitFor();assert(await p.locator('.main').evaluate(n=>n.inert));}}
 async function go(slug){await open();await p.locator('.sidebar a[href="/'+slug+'"]:visible').first().click();await ready(p,slug);await p.waitForTimeout(380);assert(await header.evaluate(n=>n===document.querySelector('header.topbar')));assert(await side.evaluate(n=>n===document.querySelector('aside.sidebar')));}
 if(!desktop){await open();await p.keyboard.press('Escape');await p.waitForFunction(()=>document.activeElement.matches('.nav-toggle'));}
 await go('exploitations');await go('cultures');await p.goBack();await ready(p,'exploitations');await p.goForward();await ready(p,'cultures');
 await p.locator('[data-trigger=language]').click();await p.getByRole('menuitemradio').filter({hasText:'العربية'}).click();assert.equal(await p.locator('.business-layout').getAttribute('dir'),'rtl');await go('tableau-de-bord');
 await p.reload();await ready(p,'tableau-de-bord');assert.equal(await p.locator('.business-layout').getAttribute('lang'),'ar');
 } finally {await ctx.close();await video.saveAs(path.join(out,label+'.webm'));await video.delete();}
}
(async()=>{fs.mkdirSync(out,{recursive:true});const b=await chromium.launch({executablePath:process.env.CHROME_BIN});
try{if(process.argv.includes('--navigation')){await navigation(b,1440,900,'navigation-desktop');await navigation(b,390,844,'navigation-mobile');}else await matrix(b);}
finally{await b.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
