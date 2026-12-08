const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const {chromium} = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const project = path.resolve(__dirname,'..');
const routes = JSON.parse(fs.readFileSync(path.join(project,'src/app/pages.ts'),'utf8').match(/readonly Page\[\] = (\[[\s\S]*?\n\]);/)[1]);
const base = process.env.ARD_BASE_URL || 'http://localhost:4200';
(async()=>{
 const browser = await chromium.launch({executablePath:process.env.CHROME_BIN});
 const page = await browser.newPage({viewport:{width:1440,height:900}});
 const results = [], errors=[];
 page.on('pageerror',e=>errors.push(e.message));
 try {
  for (const route of routes) {
   await page.goto(base+'/'+route.slug+'?controle=1');
   const main=page.locator('main [data-page="'+route.slug+'"]').first();
   await main.waitFor();
   assert.equal(new URL(page.url()).searchParams.get('controle'),'1');
   if(route.slug==='parcelle'){
    const box=await main.locator('article.info').boundingBox();
    assert(box.width>=220&&box.height>=180,'La fiche d’informations doit contenir ses libellés et valeurs');
   }
   const filters=main.locator('select:visible');
   const next=main.locator('button:visible,a[href]:visible,input:visible').first();
   const row={route:route.slug};
   if(await next.count()){await next.hover();await next.focus();row.focus=await next.evaluate(e=>e===document.activeElement);}
   if(await filters.count()){
    const filter=filters.first(),initial=await filter.inputValue();
    const value=await filter.locator('option').evaluateAll((options,old)=>options.find(o=>o.value!==old&&!o.disabled)?.value,initial);
    if(value!==undefined){await filter.selectOption(value);assert.equal(await filter.inputValue(),value);await filter.selectOption(initial);row.action='sélection puis restauration du filtre';}
   }
   if(!row.action){
    const switcher=main.getByRole('button',{name:/^(Liste|Culture & Productions|Zoom avant|Agrandir|Mois suivant)$/}).first();
    if(await switcher.count()){row.action=await switcher.innerText()||await switcher.getAttribute('aria-label');await switcher.click();}
    else {const link=main.locator('a[href^="/"]:visible').first();
     if(await link.count()){const target=await link.getAttribute('href');await link.click();await page.waitForURL(u=>u.pathname===new URL(target,base).pathname);row.action='lien vers '+target;}
    }
   }
   results.push(row);
  }
 } finally {
  await browser.close();
  fs.writeFileSync(path.join(project,'validation/standardisation/global/business-controls.json'),JSON.stringify({results,errors},null,2));
 }
 assert.equal(errors.length,0);assert.equal(results.length,24);assert(results.every(x=>x.focus!==false));
})().catch(e=>{console.error(e);process.exitCode=1;});