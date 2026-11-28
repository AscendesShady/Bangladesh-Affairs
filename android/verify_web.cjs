const {chooseLayer}=require('../qa/ui.cjs');
// Exercise the exact APK assets at the intercepted local HTTPS origin.
const {chromium}=require('../qa/runtime.cjs');
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const root=path.resolve(__dirname,'../.android-build/assets/app');
(async()=>{
 const browser=await chromium.launch({channel:'chrome',headless:true}),checks=[],errors=[],requests=[];
 const check=(value,name)=>{assert.ok(value,name);checks.push(name);};
 try{
  const context=await browser.newContext({viewport:{width:390,height:844},isMobile:true,hasTouch:true,serviceWorkers:'block'});
  await context.route('**/*',async route=>{
   const url=new URL(route.request().url());requests.push(url.href);
   if(url.origin!=='https://appassets.androidplatform.net'||!url.pathname.startsWith('/app/'))throw new Error('Unexpected network dependency: '+url.href);
   const file=path.resolve(root,url.pathname.slice(5));assert.ok(file.startsWith(root+path.sep));
   const types={'.html':'text/html; charset=utf-8','.js':'text/javascript; charset=utf-8','.css':'text/css; charset=utf-8','.png':'image/png','.woff2':'font/woff2','.webp':'image/webp','.txt':'text/plain; charset=utf-8'};
   await route.fulfill({status:200,contentType:types[path.extname(file)]||'text/plain',body:fs.readFileSync(file)});
  });
  const page=await context.newPage();page.on('pageerror',e=>errors.push(e.message));
  await page.goto('https://appassets.androidplatform.net/app/index.html',{waitUntil:'networkidle'});await page.waitForSelector('.district');
  check(await page.locator('.district').count()===64,'All 64 packaged districts');check(!(await page.locator('#map-loading').isVisible()),'Packaged startup completes');
  check(!(await page.locator('#app-recovery').isVisible()),'No startup error');check(await page.locator('#install').count()===0,'No website installer');
  await page.locator('#directory [data-district=Dhaka]').click();check(await page.locator('#detail h2').textContent()==='Dhaka','District selection');
  const before=await page.locator('#geography').getAttribute('transform');await page.locator('#zoom-in').click();check(await page.locator('#geography').getAttribute('transform')!==before,'Map zoom');await page.locator('#zoom-reset').click();
  for(const [layer,count] of [['gi',64],['communities',20],['places',32],['nature',10]]){await chooseLayer(page,layer);check(await page.locator('.directory-item').count()===count,'Packaged '+layer+' directory');}
  await chooseLayer(page,'history');await page.locator('#timeline-slider').press('Home');check((await page.locator('#timeline-date').textContent()).includes('3rd century'),'First timeline stop');await page.locator('#timeline-slider').press('End');check((await page.locator('#timeline-date').textContent()).includes('June 2026'),'Last timeline stop');
  await page.locator('[data-tab=facts]').click();check(await page.locator('.fact-card').count()===91,'All 91 packaged facts');await page.locator('[data-save=fact-1]').click();await page.reload({waitUntil:'networkidle'});await page.waitForSelector('.fact-card');check(await page.locator('#saved-count').textContent()==='1','Saved cards survive reload');
  await page.locator('#practice').click();check(await page.locator('[data-answer]').count()===4,'Packaged practice questions');await page.locator('[data-answer="0"]').click();check((await page.locator('#quiz-feedback').textContent()).length>0,'Practice answer feedback');await page.locator('#quiz-dialog [data-close]').click();
  await page.locator('[data-tab=syllabus]').click();check(await page.locator('.syllabus-card').count()===14,'Both syllabi, 14 topics');await page.locator('.source-images summary').click();check(await page.locator('.source-images img').evaluateAll(xs=>xs.every(x=>x.complete&&x.naturalWidth>0)),'Original syllabus images included');
  check(await page.evaluate(()=>document.fonts.check('16px AtlasBangla')),'Bengali font available');check(!requests.some(u=>/\.geojson|\.json|sw\.js|manifest/.test(u)),'No data fetch, service worker or manifest requests');
  check(errors.length===0,'No packaged runtime errors');
  await page.locator('[data-tab=map]').click();await chooseLayer(page,'districts');await page.locator('#clear').click();
  for(const [width,height] of [[320,640],[390,844],[844,390],[800,1280],[1280,800],[1600,1000]]){
   await page.setViewportSize({width,height});
   for(const tab of ['map','facts','syllabus']){
    await page.locator(`[data-tab=${tab}]`).click();
    check(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1),`${tab} fits ${width}x${height}`);
   }
   await page.locator('[data-tab=map]').click();await page.evaluate(()=>scrollTo(0,0));
   check(await page.locator('[data-layer]').evaluateAll(xs=>{const visible=xs.filter(x=>x.getBoundingClientRect().height>0);return visible.length?visible.every(x=>x.getBoundingClientRect().height>=44):document.querySelector('#map-layer-select').getBoundingClientRect().height>=48;}),`Touch targets ${width}x${height}`);
   const layout=await page.evaluate(()=>{const map=document.querySelector('#map-card')||document.querySelector('.map-card'),rail=document.querySelector('.explore-panel'),a=map.getBoundingClientRect(),b=rail.getBoundingClientRect();return {side:b.left>=a.right-2,sameRow:Math.abs(a.top-b.top)<2,top:document.querySelector('#map').getBoundingClientRect().top};});
   if(width>=768&&height>500)check(layout.side&&layout.sameRow,`Tablet map and details share width at ${width}x${height}`);
   else check(!layout.side,`Phone details stack at ${width}x${height}`);
   await page.screenshot({path:path.resolve(__dirname,`../.android-build/layout-${width}x${height}.png`),fullPage:false});
   if(layout.top>=390)console.log(await page.evaluate(()=>Object.fromEntries(['.app-header','.atlas-toolbar','.map-top','.map-filters','#map'].map(s=>{const e=document.querySelector(s),r=e.getBoundingClientRect();return [s,{top:r.top,height:r.height,width:r.width}];}))));
   check(layout.top<390,`Map appears without a promotional hero ${width}x${height}`);
  }
  check(errors.length===0,'No responsive runtime errors');
  fs.writeFileSync(path.resolve(__dirname,'../.android-build/web-results.json'),JSON.stringify({checks:checks.length,results:checks,requests,errors},null,2));console.log(checks.length+' APK web-content checks passed without a website or data downloads.');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
