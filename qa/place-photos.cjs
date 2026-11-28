const {chromium}=require('./runtime.cjs');const {chooseLayer}=require('./ui.cjs');
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict'),crypto=require('node:crypto');
const root=path.resolve(__dirname,'..'),places=JSON.parse(fs.readFileSync(path.join(root,'assets/data/places.json'))),manifest=JSON.parse(fs.readFileSync(path.join(root,'qa/place-photo-sources.json'))),results=[],errors=[],requests=[];
const check=(ok,name)=>{assert.ok(ok,name);results.push(name);};
(async()=>{
 check(manifest.length===42&&places.every(p=>p.photo),'All 42 places have a credited photo');
 for(const p of places){const m=manifest.find(x=>x.id===p.id),file=path.resolve(root,p.photo.src);check(file.startsWith(path.join(root,'assets/photos')+path.sep)&&fs.existsSync(file),p.id+': local offline asset');check(crypto.createHash('sha256').update(fs.readFileSync(file)).digest('hex')===m.sha256,p.id+': verified photo bytes');check(p.photo.author&&p.photo.license&&p.photo.source.startsWith('https://commons.wikimedia.org/wiki/File:')&&p.photo.licenseUrl.startsWith('https://creativecommons.org/'),p.id+': source, author and licence');}
 check(manifest.reduce((n,p)=>n+p.bytes,0)<2500000&&manifest.every(p=>p.width<=640&&p.height<=640&&p.bytes<120000),'All photos optimized for the app');
 const browser=await chromium.launch({channel:'chrome',headless:true});try{
  for(const [target,folder] of [['APK',path.join(root,'.android-build/assets/app')],['Pages',path.resolve(root,'../GitHub-Pages')]]){
   const context=await browser.newContext({viewport:{width:390,height:844},isMobile:true,hasTouch:true,serviceWorkers:'block'});
   await context.route('**/*',async route=>{const url=new URL(route.request().url());requests.push(url.href);assert.equal(url.origin,'https://appassets.androidplatform.net');const file=path.resolve(folder,url.pathname.slice(1)||'index.html');assert.ok(file.startsWith(folder+path.sep));await route.fulfill({body:fs.readFileSync(file),contentType:({'.html':'text/html','.js':'application/javascript','.css':'text/css','.png':'image/png','.webp':'image/webp','.woff2':'font/woff2'})[path.extname(file)]||'text/plain'});});
   const page=await context.newPage();page.on('pageerror',e=>errors.push(e.message));await page.goto('https://appassets.androidplatform.net/index.html',{waitUntil:'networkidle'});await page.waitForSelector('.district');
   for(const [width,height] of [[390,844],[1280,800]]){
    await page.setViewportSize({width,height});
    for(const [layer,count] of [['places',32],['nature',10]]){
     await chooseLayer(page,layer);await page.locator('#clear').click();check(await page.locator('#directory .place-thumb').count()===count,`${target} ${width}: ${layer} thumbnails`);
     for(const p of places.filter(p=>layer==='nature'?p.kind==='Nature':p.kind!=='Nature')){
      await page.locator(`#directory [data-record="${p.id}"]`).click();const photo=page.locator('#detail .place-photo-image');await photo.scrollIntoViewIfNeeded();await photo.evaluate(e=>e.decode());
      check(await photo.evaluate(e=>e.complete&&e.naturalWidth>0&&e.getAttribute('alt').length>5),`${target} ${width} ${p.id}: photo loads with alt text`);
      check(await page.locator('#detail .place-photo a').first().getAttribute('href')===p.photo.source&&await page.locator('#detail .place-photo a').last().getAttribute('href')===p.photo.licenseUrl,`${target} ${width} ${p.id}: visible credit links`);
      check(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1),`${target} ${width} ${p.id}: clean screen width`);
     }
    }
    await chooseLayer(page,'places');await page.locator('#clear').click();await page.locator('#directory [data-record=place-22]').click();await page.locator('.place-photo-image').evaluate(e=>e.decode());await page.locator('#detail').scrollIntoViewIfNeeded();await page.screenshot({path:path.join(root,`.android-build/place-photo-${target}-${width}.png`)});
    await page.locator('#directory').evaluate(e=>e.scrollTop=0);await page.locator('#directory').scrollIntoViewIfNeeded();await page.screenshot({path:path.join(root,`.android-build/place-directory-${target}-${width}.png`)});
    await chooseLayer(page,'districts');check(await page.locator('.place-thumb,.place-photo').count()===0,`${target} ${width}: photos stay out of district list`);
   }
   await context.close();
  }
  check(errors.length===0,'No photo runtime errors');check(requests.every(u=>u.startsWith('https://appassets.androidplatform.net/')),'Photos never request internet hosts at runtime');
  fs.writeFileSync(path.join(root,'.android-build/place-photo-results.json'),JSON.stringify({checks:results.length,results,errors},null,2));console.log(results.length+' photo source, offline rendering, credit and layout checks passed.');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
