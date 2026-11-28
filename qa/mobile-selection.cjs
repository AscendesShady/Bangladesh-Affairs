const {chromium}=require('./runtime.cjs');
const {chooseLayer}=require('./ui.cjs');
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const root=path.resolve(__dirname,'..'),results=[],errors=[];
const check=(ok,name)=>{assert.ok(ok,name);results.push(name);};
(async()=>{const browser=await chromium.launch({channel:'chrome',headless:true});try{
 for(const [target,folder] of [['APK',path.join(root,'.android-build/assets/app')],['Pages',path.resolve(root,'../GitHub-Pages')]]){
  const context=await browser.newContext({viewport:{width:390,height:844},hasTouch:true,isMobile:true,serviceWorkers:'block'});
  await context.route('**/*',async route=>{const file=path.resolve(folder,new URL(route.request().url()).pathname.slice(1)||'index.html');assert.ok(file.startsWith(folder+path.sep));await route.fulfill({body:fs.readFileSync(file),contentType:({'.html':'text/html','.js':'application/javascript','.css':'text/css','.png':'image/png','.woff2':'font/woff2','.webp':'image/webp'})[path.extname(file)]||'text/plain'});});
  const page=await context.newPage();page.on('pageerror',e=>errors.push(e.message));await page.goto('https://appassets.androidplatform.net/index.html',{waitUntil:'networkidle'});await page.waitForSelector('.district');
  for(const [width,height] of [[320,640],[360,780],[390,844],[412,915],[1280,800]]){
   await page.setViewportSize({width,height});await page.locator('[data-tab=map]').click();await chooseLayer(page,'districts');await page.locator('#clear').click();
   if(width<=700){
    check(await page.locator('#map-layer-select').isVisible(),`${target} ${width}: one spacious Explore control`);
    const r=await page.locator('.map-filters .search-field').boundingBox(),d=await page.locator('#division').boundingBox();
    check(r.width>width*.7&&d.width>width*.8&&d.y>=r.y+r.height,`${target} ${width}: full-width search and separate division row`);
    check(await page.locator('#map-layer-select').evaluate(e=>getComputedStyle(e).fontSize)==='16px',`${target} ${width}: legible layer selector`);
   }
   for(const tab of ['map','facts','syllabus']){await page.locator(`[data-tab=${tab}]`).click();check(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1),`${target} ${width}: ${tab} fits screen`);}
   await page.locator('[data-tab=map]').click();await page.locator('#clear').click();
   check(await page.locator('#map').evaluate(e=>getComputedStyle(e).touchAction)==='pan-x pan-y',`${target} ${width}: map allows native one-finger page scroll`);
   await page.evaluate(()=>{const fills=new Map([...document.querySelectorAll('.district')].map(e=>[e,getComputedStyle(e).fill]));for(const e of document.querySelectorAll('.district')){e.focus();e.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',bubbles:true}));const s=getComputedStyle(e);if(s.outlineStyle!=='none'||s.fill!==fills.get(e))throw new Error('District acquired a rectangle');}});
   check(await page.locator('.district').count()===64,`${target} ${width}: all districts remain available after selection`);
   await page.locator('#map').scrollIntoViewIfNeeded();await page.locator('.district[aria-label^="Dhaka district,"]').tap();
   check(await page.locator('.district[aria-label^="Dhaka district,"]').evaluate(e=>document.activeElement!==e&&getComputedStyle(e).outlineStyle==='none'),`${target} ${width}: touch selection leaves no focus box`);
   for(const layer of ['gi','communities','places','nature']){
    await chooseLayer(page,layer);await page.locator('#clear').click();
    const focused=await page.locator('.marker').evaluateAll(es=>es.map(e=>{e.focus();const s=getComputedStyle(e),c=getComputedStyle(e.querySelector('circle'));return s.outlineStyle==='none'&&s.boxShadow==='none'&&parseFloat(c.strokeWidth)>=4;}));
    check(focused.length>0&&focused.every(Boolean),`${target} ${width}: ${layer} markers have circular focus without boxes`);
   }
   await chooseLayer(page,'districts');await page.locator('#clear').click();await page.evaluate(()=>scrollTo(0,0));
   if(width===390||width===1280)await page.screenshot({path:path.join(root,`.android-build/phone-layout-${target}-${width}.png`)});
  }
  await context.close();
 }
 check(errors.length===0,'No selection or phone-layout runtime errors');fs.writeFileSync(path.join(root,'.android-build/mobile-selection-results.json'),JSON.stringify({checks:results.length,results,errors},null,2));console.log(results.length+' mobile layout and map selection checks passed.');
}finally{await browser.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
