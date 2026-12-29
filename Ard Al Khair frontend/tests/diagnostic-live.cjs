const assert = require('node:assert/strict');
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const path = require('node:path');

const base = process.env.ARD_BASE_URL || 'http://127.0.0.1:4200';
const image = path.resolve(__dirname, '../src/assets/images/ferme-al-atlas/corn.png');

(async () => {
  const browser = await chromium.launch({ executablePath: process.env.CHROME_BIN });
  const page = await browser.newPage();
  page.setDefaultTimeout(15000);
  try {
    await page.goto(base + '/diagnostic');
    const culture = page.getByLabel('Culture', { exact: true });
    await culture.selectOption('Corn_(maize)');
    await page.locator('input[type=file]').setInputFiles(image);
    await page.getByRole('button', { name: 'Analyser l’image' }).click();
    await page.getByText('Diagnostic V7.6-E3 enregistré.', { exact: false }).waitFor();

    assert.notEqual(await page.getByText('Résultat en attente', { exact: true }).count(), 1);
    assert.equal(await page.locator('.top-hypotheses').isVisible(), true);
    assert.equal(await page.locator('.top-hypotheses li').count(), 3);
    assert.equal(await page.getByText('Corn_(maize)', { exact: true }).count() >= 1, true);
    assert.equal(await page.locator('table tbody tr').count() >= 1, true);
    assert.match(await page.locator('table tbody tr').first().locator('img').getAttribute('src'), /\/api\/v1\/disease\/predictions\/[^/]+\/image/);

    await culture.selectOption('Potato');
    await page.locator('input[type=file]').setInputFiles(image);
    await page.getByRole('button', { name: 'Analyser l’image' }).click();
    await page.getByText('Diagnostic V7.6-E3 enregistré.', { exact: false }).waitFor();
    assert.equal(await page.getByText('Potato', { exact: true }).count() >= 1, true);
    assert.equal(await page.locator('table tbody tr').count() >= 2, true);
  } finally {
    await browser.close();
  }
})().catch(error => {
  console.error(error);
  process.exitCode = 1;
});
