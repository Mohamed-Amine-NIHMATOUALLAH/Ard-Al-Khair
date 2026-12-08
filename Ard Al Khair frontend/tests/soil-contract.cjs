const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const ts = require('typescript');
const root = path.resolve(__dirname, '..');
const source = fs.readFileSync(path.join(root,'src/app/pages/ferme/soil.ts'),'utf8');
const js = ts.transpileModule(source,{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
const model = {};
new Function('exports', js)(model);
const spec = JSON.parse(fs.readFileSync(path.resolve(root,'../Ard Al Khair Backend/contracts/openapi/parcel-soil-v1.draft.json'),'utf8'));
const {properties} = spec.components.schemas.Soil;
assert.deepEqual(Object.keys(model.emptySoil()).sort(),Object.keys(properties).sort());
for(const [key,values] of Object.entries({texture:model.textures,origin:model.origins,drainage:model.drainages})){
 assert.deepEqual(Object.keys(values),properties[key].enum);
}
for(const field of model.measures){
 const s=model.emptySoil();
 assert.equal(s[field.key],null);
 assert.equal(model.soilError({...s,[field.key]:-1}),'Valeur hors limites');
 if(field.max!==null){
  assert.equal(properties[field.key].maximum,field.max);
  assert.equal(model.soilError({...s,[field.key]:field.max+1}),'Valeur hors limites');
 }
}
const start=model.emptySoil(),first={...start,ph:0},second={...start,ph:null,texture:'CLAY'};
const h1=model.soilHistory({}, first),h2=model.soilHistory({soilHistory:h1},second);
assert.equal(h1.length,1);assert.equal(h2.length,2);assert.equal(h2[0].ph,0);assert.equal(h2[1].ph,null);
assert.strictEqual(model.soilHistory({soilHistory:h2},{...second}),h2);
first.ph=10;assert.equal(h2[0].ph,0);
console.log('Contrat, plages et historique agronomique vérifiés.');
