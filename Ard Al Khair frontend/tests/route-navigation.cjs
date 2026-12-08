const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const root=path.resolve(__dirname,'..'),base=process.env.ARD_BASE_URL||'http://localhost:4200';
const routes=JSON.parse(fs.readFileSync(path.join(root,'src/app/pages.ts'),'utf8').match(/readonly Page\[\] = (\[[\s\S]*?\n\]);/)[1]);
(async()=>{
 const b=await chromium.launch({executablePath:process.env.CHROME_BIN}),p=await b.newPage({viewport:{width:1440,height:900}});
 const visited=[];let documents=0;p.on('request',r=>{if(r.resourceType()==='document'&&r.isNavigationRequest())documents++;});
 try{
  await p.goto(base+'/tableau-de-bord');const header=p.locator('.topbar'),side=p.locator('.sidebar');
  const firstHeader=await header.elementHandle(),firstSide=await side.elementHandle();
  await header.locator('.nav-toggle').click();
  const collapsed=p.locator('.business-layout');await collapsed.evaluate(el=>el.getBoundingClientRect());
  for(const route of routes){
   const input=header.locator('input');await input.fill(route.label);
   await header.locator('.search-results a[href="/'+route.slug+'"]').click();
   await p.locator('[data-page="'+route.slug+'"]').first().waitFor();
   assert.equal(await firstHeader.evaluate(n=>n===document.querySelector('.topbar')),true);
   assert.equal(await firstSide.evaluate(n=>n===document.querySelector('.sidebar')),true);
   assert.match(await collapsed.getAttribute('class'),/collapsed/);
   assert.equal(await header.locator('.section-title strong').textContent(),route.label);
   assert.equal(await side.locator('.dashboard-nav-row.here').count(),1);
   const icon=header.locator('.header-home');await icon.evaluate(async i=>{await i.decode();});
   visited.push(route.slug);
  }
  assert.equal(documents,1);
  await p.setViewportSize({width:390,height:844});await header.locator('.nav-toggle').click();await p.locator('.drawer-shade').click({position:{x:375,y:400}});
  await p.waitForFunction(()=>document.activeElement.matches('.nav-toggle'));
  await p.setViewportSize({width:768,height:1024});await p.waitForFunction(()=>document.querySelector('.business-layout').classList.contains('collapsed'));
  await header.locator('.nav-toggle').click();await p.waitForFunction(()=>!document.querySelector('.business-layout').classList.contains('collapsed'));
  await p.setViewportSize({width:1440,height:900});await header.locator('[data-trigger=profile]').click();await p.locator('.account-identity').waitFor();await p.keyboard.press('Escape');
  fs.writeFileSync(path.join(root,'validation/standardisation/global/route-navigation.json'),JSON.stringify({documents,visited,persistentHeader:true,persistentSidebar:true},null,2));
 }finally{await b.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});