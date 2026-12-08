const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const { createServer } = require('node:http');
const { readFile } = require('node:fs/promises');
const { mkdirSync, writeFileSync } = require('node:fs');
const { resolve, extname } = require('node:path');

const slugs = ["parcelles","parcelle-saine","parcelle","diagnostic","cultures","diagnostics","irrigations","mesures","historique-meteo","ferme","exploitations","planification","interventions","supervision","recalcul","irrigation","simulation","tableau-de-bord","previsions-irrigation","alertes","capteurs","evolution-meteo","sources","meteo"];
const types = {'.js':'text/javascript','.css':'text/css','.png':'image/png','.html':'text/html'};
const root = resolve(__dirname,'../dist/ard-al-khair/browser');
const server = createServer(async (request,response) => {
  const relative = new URL(request.url,'http://127.0.0.1').pathname.slice(1);
  const file = extname(relative) ? relative : 'index.html';
  try {
    response.setHeader('Content-Type',types[extname(file)] ?? 'application/octet-stream');
    response.end(await readFile(resolve(root,file)));
  } catch {
    response.writeHead(404).end();
  }
});
server.listen(0,'127.0.0.1',async () => {
  let browser;
  const rows = [];
  const tests = [];
  try {
    browser = await chromium.launch({executablePath:process.env.CHROME_BIN,headless:true, timeout:25000});
    const page = await browser.newPage({viewport:{width:1672,height:941},acceptDownloads:true});
    page.setDefaultTimeout(8000);
    const errors = [];
    page.on('console', message=>{if(message.type()==='error') errors.push(message.text());});
    page.on('pageerror',error=>errors.push(error.message));
    page.on('response',response=>{if (response.status() >= 400) errors.push(response.status()+' '+response.url());});
    const base = 'http://127.0.0.1:'+server.address().port;

    const assert = (condition,message)=>{if(!condition) throw new Error(message); tests.push(message);};
    await page.goto(base+'/parcelles');
    await page.getByRole('button',{name:'Liste',exact:true}).click();
    await page.getByRole('button',{name:'Sélectionner P-02'}).click();
    await page.getByRole('link',{name:'Voir les détails'}).click();
    await page.locator('[data-page=parcelle]').waitFor();
    assert(page.url().endsWith('/parcelle'),'Carte, liste, sélection P-02 et route de détail');
    await page.getByRole('button',{name:'Culture & Productions'}).click();
    assert(await page.getByRole('heading',{name:'Culture actuelle'}).isVisible(),'Onglet de culture');
    await page.goto(base+'/diagnostics');
    await page.getByLabel('Culture',{exact:true}).selectOption('Tomate');
    assert(await page.locator('tbody tr').count()===3,'Filtre Culture sur historique des diagnostics');
    const downloadEvent = page.waitForEvent('download');
    await page.getByRole('button',{name:'Exporter (CSV)'}).click();
    assert((await downloadEvent).suggestedFilename()==='diagnostics.csv','Export CSV');
    await page.goto(base+'/diagnostic');
    await page.locator('input[type=file]').setInputFiles(resolve(__dirname,'../src/assets/images/tomate.png'));
    assert(await page.getByText('tomate.png',{exact:true}).isVisible(),'Import et aperçu de photo');
    await page.getByRole('button',{name:'Analyser l’image'}).click();
    await page.getByRole('status').filter({hasText:/Exemple de résultat/}).waitFor();
    assert(await page.getByRole('status').isVisible(),'Diagnostic simulé signalé');
    await page.goto(base+'/planification');
    await page.getByRole('button',{name:'Enregistrer la planification'}).click();
    await page.locator('tbody tr').nth(3).waitFor();
    assert(await page.locator('tbody tr').count()===4,'Planification ajoutée au tableau');
    await page.getByRole('textbox',{name:'Rechercher une page'}).fill('alertes climatiques');
    await page.locator('.search-results').getByRole('link',{name:'Alertes climatiques'}).click();
    await page.locator('[data-page=alertes]').waitFor();
    assert(page.url().endsWith('/alertes'),'Recherche et navigation Angular');
    await page.setViewportSize({width:390,height:844});
    let mobileOverflow = false;
    for (const slug of ['tableau-de-bord','diagnostics','planification','exploitations','parcelles']) {
      await page.goto(base+'/'+slug);
      await page.locator('[data-page="'+slug+'"]').waitFor();
      mobileOverflow ||= await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth);
    }
    assert(!mobileOverflow,'Largeur 390 px sans débordement global sur cinq vues');
  } catch (error) {
    console.error(error);
    process.exitCode = 1;
  } finally {
    writeFileSync(resolve(__dirname,'../validation/standardisation/global/regressions.json'),JSON.stringify({rows,tests},null,2));
    console.log(JSON.stringify({rows,tests}));
    await browser?.close();
    server.close();
  }
});
