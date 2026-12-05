const {chromium}=require('./runtime.cjs');const {chooseLayer}=require('./ui.cjs');
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict'),crypto=require('node:crypto');
const root=path.resolve(__dirname,'..'),products=JSON.parse(fs.readFileSync(path.join(root,'assets/data/gi.json'))),manifest=JSON.parse(fs.readFileSync(path.join(root,'qa/gi-photo-sources.json'))),checks=[],errors=[],requests=[];
const check=(ok,name)=>{assert.ok(ok,name);checks.push(name);};
(async()=>{
 check(products.length===64&&manifest.length===64&&products.every(p=>p.photo),'All 64 existing GI records have photos');
 const unique=new Set(manifest.map(p=>p.asset));check(unique.size===57,'Shared photos are bundled once');let bytes=0;
 for(const asset of unique)bytes+=fs.statSync(path.join(root,'assets/gi-photos',asset)).size;
 check(bytes<3000000,'GI images add less than 3 MB');
 const credits=fs.readFileSync(path.join(root,'assets/gi-photos/CREDITS.md'),'utf8');
 for(const p of products){
  const m=manifest.find(x=>x.id===p.id),file=path.resolve(root,p.photo.src);
  check(file.startsWith(path.join(root,'assets/gi-photos')+path.sep)&&fs.existsSync(file),p.id+': local offline image');
  check(crypto.createHash('sha256').update(fs.readFileSync(file)).digest('hex')===m.sha256,p.id+': verified image hash');
  check(p.photo.author&&p.photo.license&&p.photo.source.startsWith('https://commons.wikimedia.org/wiki/File:')&&p.photo.licenseUrl.startsWith('https://creativecommons.org/'),p.id+': complete licensed source');
  check(m.width<=640&&m.height<=640&&m.bytes<180000&&credits.includes(p.name)&&credits.includes(p.photo.author),p.id+': optimized with retained credits');
 }
 const browser=await chromium.launch({channel:'chrome',headless:true});try{
  for(const [target,folder] of [['APK',path.join(root,'.android-build/assets/app')],['Pages',path.resolve(root,'../GitHub-Pages')]]){
   const context=await browser.newContext({viewport:{width:390,height:844},isMobile:true,hasTouch:true,serviceWorkers:'block'});
   await context.route('**/*',async route=>{const url=new URL(route.request().url());requests.push(url.href);assert.equal(url.origin,'https://appassets.androidplatform.net');const file=path.resolve(folder,url.pathname.slice(1)||'index.html');assert.ok(file.startsWith(folder+path.sep));await route.fulfill({body:fs.readFileSync(file),contentType:({'.html':'text/html','.js':'application/javascript','.css':'text/css','.png':'image/png','.webp':'image/webp','.woff2':'font/woff2'})[path.extname(file)]||'text/plain'});});
   const page=await context.newPage();page.on('pageerror',e=>errors.push(e.message));await page.goto('https://appassets.androidplatform.net/index.html',{waitUntil:'networkidle'});await page.waitForSelector('.district');
   for(const [width,height] of [[390,844],[320,740],[1280,800]]){
    await page.setViewportSize({width,height});await chooseLayer(page,'gi');await page.locator('#clear').click();
    check(await page.locator('#directory .place-thumb').count()===64,`${target} ${width}: 64 small directory thumbnails`);
    for(const p of products.filter(p=>width===390||[1,3,4,16,24,38,42,47,55,61].includes(p.number))){
     await page.locator(`#directory [data-record="${p.id}"]`).click();const photo=page.locator('#detail .place-photo-image');await photo.scrollIntoViewIfNeeded();await photo.evaluate(e=>e.decode());
     check(await photo.evaluate(e=>e.complete&&e.naturalWidth>0&&e.getAttribute('alt').length>5&&getComputedStyle(e).objectFit==='contain'),`${target} ${width} ${p.id}: complete product visible with alt text`);
     check(await page.locator('#detail .place-photo a').first().getAttribute('href')===p.photo.source&&await page.locator('#detail .place-photo a').last().getAttribute('href')===p.photo.licenseUrl,`${target} ${width} ${p.id}: creator and licence links`);
     check(await page.locator('.photo-context').textContent()===(p.photo.representative?'Representative image. ':'')+p.photo.caption,`${target} ${width} ${p.id}: honest visible photo caption`);
     check(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1),`${target} ${width} ${p.id}: no horizontal overflow`);
    }
    await page.locator('#directory [data-record=gi-22]').click();await page.locator('.place-photo-image').evaluate(e=>e.decode());await page.locator('#detail').screenshot({path:path.join(root,`.android-build/gi-detail-${target}-${width}.png`)});
    await page.locator('#directory').evaluate(e=>e.scrollTop=0);await page.locator('#directory').screenshot({path:path.join(root,`.android-build/gi-directory-${target}-${width}.png`)});
   }
   await context.close();
  }
  check(errors.length===0,'No GI photo runtime errors');check(requests.every(u=>u.startsWith('https://appassets.androidplatform.net/')),'All GI study images load without internet hosts');
  fs.writeFileSync(path.join(root,'.android-build/gi-photo-results.json'),JSON.stringify({checks:checks.length,products:64,uniquePhotos:57,bytes,results:checks,errors},null,2));console.log(checks.length+' GI source, offline rendering, caption, credit and layout checks passed.');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
