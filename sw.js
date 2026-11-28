const VERSION='v1.5.0';
// Prefix includes the deployment scope so unrelated GitHub Pages apps keep their caches.
const PREFIX='bangladesh-affairs:'+self.registration.scope+':';
const CACHE=PREFIX+VERSION;
const CORE=["./","./index.html","./assets/offline.js","./assets/style.css","./assets/glass.css","./assets/fonts/bangla.woff2","./assets/fonts/OFL.txt","./assets/icons/icon-192.png","./assets/icons/icon-512.png","./assets/vendor/d3-LICENSE.txt","./manifest.webmanifest","./sources/bangladesh-affairs-syllabus.png","./sources/geography-environment-syllabus.png","./assets/photos/CREDITS.md","./assets/photos/place-0.webp","./assets/photos/place-1.webp","./assets/photos/place-10.webp","./assets/photos/place-11.webp","./assets/photos/place-12.webp","./assets/photos/place-13.webp","./assets/photos/place-14.webp","./assets/photos/place-15.webp","./assets/photos/place-16.webp","./assets/photos/place-17.webp","./assets/photos/place-18.webp","./assets/photos/place-19.webp","./assets/photos/place-2.webp","./assets/photos/place-20.webp","./assets/photos/place-21.webp","./assets/photos/place-22.webp","./assets/photos/place-23.webp","./assets/photos/place-24.webp","./assets/photos/place-25.webp","./assets/photos/place-26.webp","./assets/photos/place-27.webp","./assets/photos/place-28.webp","./assets/photos/place-29.webp","./assets/photos/place-3.webp","./assets/photos/place-30.webp","./assets/photos/place-31.webp","./assets/photos/place-32.webp","./assets/photos/place-33.webp","./assets/photos/place-34.webp","./assets/photos/place-35.webp","./assets/photos/place-36.webp","./assets/photos/place-37.webp","./assets/photos/place-38.webp","./assets/photos/place-39.webp","./assets/photos/place-4.webp","./assets/photos/place-40.webp","./assets/photos/place-41.webp","./assets/photos/place-5.webp","./assets/photos/place-6.webp","./assets/photos/place-7.webp","./assets/photos/place-8.webp","./assets/photos/place-9.webp"];
self.addEventListener('install',event=>{event.waitUntil((async()=>{
  const cache=await caches.open(CACHE);
  // Bypass the HTTP cache when assembling a release, then activate only a complete shell.
  await cache.addAll(CORE.map(file=>new Request(new URL(file,self.registration.scope),{cache:'reload'})));
  await self.skipWaiting();
})());});
self.addEventListener('activate',event=>{event.waitUntil((async()=>{const keys=await caches.keys();await Promise.all(keys.filter(k=>k.startsWith(PREFIX)&&k!==CACHE).map(k=>caches.delete(k)));await self.clients.claim();for(const client of await self.clients.matchAll())client.postMessage({type:'OFFLINE_READY'});})());});
self.addEventListener('fetch',event=>{
  if(event.request.method!=='GET')return;
  const url=new URL(event.request.url),scope=new URL(self.registration.scope);
  if(url.origin!==scope.origin||!url.pathname.startsWith(scope.pathname))return;
  if(event.request.mode==='navigate')event.respondWith((async()=>{
    // A repair link must reach the recovery code even if an old shell is cached.
    if(url.searchParams.get('repair')==='1')return fetch(new Request(event.request,{cache:'reload'}));
    const saved=await (await caches.open(CACHE)).match(new URL('./index.html',self.registration.scope).href);
    return saved||fetch(event.request);
  })());
  else event.respondWith((async()=>{const cache=await caches.open(CACHE),saved=await cache.match(event.request,{ignoreSearch:true});if(saved)return saved;return fetch(event.request);})());
});
