const fs=require('node:fs'),path=require('node:path');
const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const root=path.resolve(__dirname,'..'), out=path.join(root,'validation/standardisation/global');
const routes=JSON.parse(fs.readFileSync(path.join(root,'src/app/pages.ts'),'utf8').match(/readonly Page\[\] = (\[[\s\S]*?\n\]);/)[1]);
const base=process.env.ARD_BASE_URL||'http://localhost:4200';
const technical=/^(?:Ferme |Domaine |Exploitation Oued|P-\d|CAP-|ERA5|SMAP|NDVI|Sidi |Meknès$|Agadir$|Berkane$|Fès$|Khouribga$|Picholine$|ARD AL KHAIR|PNG|JPEG|[0-9\s.,:–/%°+-]+(?:ha|mm|h|m³|°C|km\/h)?$)/;
(async()=>{
 const b=await chromium.launch({executablePath:process.env.CHROME_BIN});
 const results={};
 try{
 for(const route of routes){
  const data={};const p=await b.newPage();
  for(const lang of ['fr','en','ar']){
   await p.goto(base+'/'+route.slug);
   await p.evaluate(l=>localStorage.setItem('ard-al-khair.language',l),lang);await p.reload();
   await p.locator('[data-page="'+route.slug+'"]').first().waitFor();
   data[lang]=await p.locator('main').evaluate(main=>{
    const tree=document.createTreeWalker(main,NodeFilter.SHOW_TEXT);const names=new Set();
    while(tree.nextNode()){
     const n=tree.currentNode;if(!n.parentElement?.getClientRects().length)continue;
     const text=n.textContent.trim();if(text.length>1)names.add(text);
    }
    return [...names];
   });
  }
  results[route.slug]={};for(const lang of ['en','ar']){
   const same=data[lang].filter(s=>data.fr.includes(s)&&/[A-Za-zÀ-ÿ]{3}/.test(s)&&!technical.test(s));
   results[route.slug][lang]={labels:data[lang].length,identical:same};
  }await p.close();
 }
 fs.writeFileSync(path.join(out,'language-audit.json'),JSON.stringify(results,null,2));
 }finally{await b.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});