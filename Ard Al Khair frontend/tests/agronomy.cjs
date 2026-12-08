const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const base=process.env.ARD_BASE_URL||'http://localhost:4200';
const project=path.resolve(__dirname,'..'),out=path.resolve(project,'../docs/fullstack-audit');
const pages=JSON.parse(fs.readFileSync(path.join(project,'src/app/pages.ts'),'utf8').match(/readonly Page\[\] = (\[[\s\S]*?\n\]);/)[1]);
(async()=>{
 const b=await chromium.launch({executablePath:process.env.CHROME_BIN}),page=await b.newPage({viewport:{width:1280,height:900}});
 const checks=[],errors=[];page.setDefaultTimeout(9000);page.on('pageerror',e=>errors.push(e.message));
 const dialog=page.locator('dialog:modal');
 const button=(name)=>dialog.getByRole('button',{name,exact:true});
 async function go(slug){await page.locator('.topbar input').fill(pages.find(p=>p.slug===slug).label);await page.locator('.search-results a[href="/'+slug+'"]').click();await page.locator('[data-page="'+slug+'"]').first().waitFor();}
 try{
 await page.goto(base+'/exploitations');await page.getByRole('button',{name:'Ajouter une exploitation'}).click();
 await dialog.locator('[name=name]').fill('Domaine Test');await dialog.locator('[name=region]').fill('Fès');await dialog.locator('[name=area]').fill('42');
 await button('Enregistrer').click();await page.getByText('Domaine Test',{exact:true}).first().waitFor();checks.push('Création exploitation en session');
 await go('ferme');await page.getByRole('button',{name:/Ajouter une parcelle/}).click();
 await dialog.getByLabel('Texture du sol').selectOption('SANDY_LOAM');await dialog.getByText('Mesures et traçabilité',{exact:true}).click();
 const ph=dialog.getByLabel('pH',{exact:true});assert.equal(await ph.inputValue(),'');await ph.fill('7.1');await dialog.getByLabel('Sable (%)',{exact:true}).fill('80');await dialog.getByLabel('Argile (%)',{exact:true}).fill('30');
 await dialog.getByRole('alert').waitFor();await button('Enregistrer').click();assert(await dialog.isVisible());checks.push('Fractions incompatibles refusées');
 await dialog.getByLabel('Argile (%)',{exact:true}).fill('20');await dialog.getByLabel('Limon (%)',{exact:true}).fill('0');await button('Enregistrer').click();await page.getByRole('button',{name:'Voir P-09',exact:true}).click();await dialog.getByText('Mesures et traçabilité',{exact:true}).click();assert.equal(await ph.inputValue(),'7.1');assert.equal(await dialog.getByLabel('Limon (%)',{exact:true}).inputValue(),'0');assert.equal(await dialog.getByLabel('Profondeur exploitable (cm)').inputValue(),'');checks.push('Création et consultation du sol, zéro et inconnue distincts');await button('Fermer').click();
 await go('cultures');await page.getByRole('button',{name:/Ajouter une culture/}).click();await dialog.locator('[name=plot]').selectOption('P-09');await dialog.locator('[name=planted]').fill('2026-10-01');await dialog.locator('[name=stage]').selectOption('Production');await dialog.locator('[name=variety]').fill('Variété test');await button('Enregistrer').click();await page.locator('tbody tr').filter({hasText:'P-09'}).waitFor();checks.push('Association de culture à la nouvelle parcelle');
 await go('parcelle');await page.getByRole('button',{name:'Modifier',exact:true}).click();await dialog.getByLabel('Texture du sol').selectOption('CLAY');await dialog.getByLabel('Provenance').selectOption('LAB');await dialog.getByText('Mesures et traçabilité',{exact:true}).click();await ph.fill('6.9');await button('Enregistrer').click();await page.locator('.soil').getByText('6.9',{exact:true}).waitFor();checks.push('Modification de P-02 et consultation');
 await page.getByRole('button',{name:'Modifier',exact:true}).click();await dialog.getByLabel('Texture du sol').selectOption('SAND');await button('Annuler').click();await page.locator('.soil').getByText('Argileux',{exact:true}).waitFor();checks.push('Annulation sans mutation');
 for(const [route,selector] of [['parcelle-saine','main'],['parcelles','main'],['irrigation','.soil-context']]){await go(route);await page.locator(selector).getByText(/Argileux/).first().waitFor();}checks.push('Même texture sur les vues cartographique, sanitaire et irrigation');
 await go('parcelle');await page.setViewportSize({width:390,height:844});await page.getByRole('button',{name:'Modifier',exact:true}).click();await dialog.getByText('Mesures et traçabilité',{exact:true}).click();await page.screenshot({path:path.join(out,'soil-mobile.png')});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);await button('Annuler').click();
 for(const [code,name] of [['en','English'],['ar','العربية']]){await page.locator('[data-trigger=language]').click();await page.getByRole('menuitemradio').filter({hasText:name}).click();await page.locator('.actions button').first().click();await dialog.getByLabel(code==='en'?'Soil texture':'قوام التربة').waitFor();assert.equal(await page.locator('html').getAttribute('dir'),code==='ar'?'rtl':'ltr');await dialog.locator('footer button').first().click();}checks.push('Formulaire mobile, EN et AR/RTL');
 await page.goto(base+'/auth/callback?error=access_denied');await page.getByRole('alert').waitFor();checks.push('Refus OIDC explicite');
 assert.equal(errors.length,0);
 } finally{fs.writeFileSync(path.join(out,'agronomy-tests.json'),JSON.stringify({checks,errors},null,2));await b.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});