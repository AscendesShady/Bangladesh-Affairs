package bd.affairs.offline.tests;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Instrumentation;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ValueCallback;
import android.webkit.WebView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class OfflineTests extends Instrumentation {
    private WebView web; private Activity activity; private int checks; private boolean verifyColdSaved, verifyOnline;
    @Override public void onCreate(Bundle arguments) { super.onCreate(arguments);verifyColdSaved=arguments!=null&&"true".equals(arguments.getString("verifyColdSaved"));verifyOnline=arguments!=null&&"true".equals(arguments.getString("verifyOnline"));start(); }
    private WebView find(View view) {
        if(view instanceof WebView)return (WebView)view;
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){WebView result=find(group.getChildAt(i));if(result!=null)return result;}}
        return null;
    }
    private String js(final String expression) throws Exception {
        final CountDownLatch done=new CountDownLatch(1);final AtomicReference<String> value=new AtomicReference<>();
        runOnMainSync(new Runnable(){@Override public void run(){web.evaluateJavascript(expression,new ValueCallback<String>(){@Override public void onReceiveValue(String result){value.set(result);done.countDown();}});}});
        if(!done.await(45,TimeUnit.SECONDS))throw new AssertionError("WebView JavaScript timed out");return value.get();
    }
    private void check(boolean value,String label) {if(!value)throw new AssertionError(label);checks++;android.util.Log.i("BangladeshAffairsQA","PASS "+label);}
    private void dom(String expression,String label) throws Exception {check("true".equals(js(expression)),label);}
    private void waitForMap() throws Exception {
        long end=SystemClock.uptimeMillis()+90000;
        while(SystemClock.uptimeMillis()<end){if("true".equals(js("(function(){var loading=document.querySelector('#map-loading');var recovery=document.querySelector('#app-recovery');return document.body&&!document.body.hasAttribute('data-native-old-document')&&document.querySelectorAll('.district').length===64&&loading&&loading.hidden&&recovery&&recovery.hidden;})()")))return;Thread.sleep(500);}
        throw new AssertionError("Native app stayed on Loading");
    }
    private JSONObject release(String tag, boolean draft, boolean prerelease, String url) throws Exception {
        return new JSONObject().put("tag_name",tag).put("draft",draft).put("prerelease",prerelease)
                .put("assets",new JSONArray().put(new JSONObject().put("name","Bangladesh-Affairs.apk")
                        .put("state","uploaded").put("size",1234).put("browser_download_url",url)));
    }
    private void updateChecks() throws Exception {
        dom("document.querySelector('#update-status').textContent===''","Offline launch leaves the update check silent");
        js("document.querySelector('#about').click();document.querySelector('#check-update').click();");
        long deadline=SystemClock.uptimeMillis()+5000;
        String offline="document.querySelector('#update-status').textContent.indexOf('Offline.')===0";
        while(!"true".equals(js(offline))&&SystemClock.uptimeMillis()<deadline)Thread.sleep(100);
        dom(offline+"&&location.pathname==='/app/index.html'&&document.querySelector('#sources-dialog').open","Manual offline check keeps the atlas open and explains how to retry");
        Class<?> updates=Class.forName("bd.affairs.offline.ReleaseUpdate",true,activity.getClassLoader());
        Method parse=updates.getDeclaredMethod("latestFrom",String.class);parse.setAccessible(true);
        Method rank=updates.getDeclaredMethod("versionRank",String.class);rank.setAccessible(true);
        String base="https://github.com/AscendesShady/Bangladesh-Affairs/releases/download/";
        JSONArray releases=new JSONArray()
                .put(release("android-v1.11",false,false,base+"android-v1.11/Bangladesh-Affairs.apk"))
                .put(release("android-v1.9",false,false,base+"android-v1.9/Bangladesh-Affairs.apk"))
                .put(release("android-v2.0",false,true,base+"android-v2.0/Bangladesh-Affairs.apk"))
                .put(release("android-v3.0",true,false,base+"android-v3.0/Bangladesh-Affairs.apk"))
                .put(release("android-v4.0",false,false,"https://example.org/Bangladesh-Affairs.apk"))
                .put(release("android-v5.0",false,false,base+"android-v5.0/Bangladesh-Affairs.apk").put("assets",new JSONArray()))
                .put(release("web-v9.0",false,false,base+"web-v9.0/Bangladesh-Affairs.apk"));
        Object newer=parse.invoke(null,releases.toString());
        Field version=updates.getDeclaredField("version");version.setAccessible(true);
        check("1.11".equals(version.get(newer)),"Update check selects the highest stable Android version with the official APK URL");
        check(rank.invoke(null,"1.3").equals(rank.invoke(null,"1.3.0"))&&parse.invoke(null,"[]")==null,"Equal versions and a repository with no releases are handled");
        String installed=activity.getPackageManager().getPackageInfo(activity.getPackageName(),0).versionName;
        Object current=parse.invoke(null,new JSONArray().put(release("android-v"+installed,false,false,base+"android-v"+installed+"/Bangladesh-Affairs.apk")).toString());
        Method finish=activity.getClass().getDeclaredMethod("finishUpdateCheck",updates,boolean.class);finish.setAccessible(true);
        Field manual=activity.getClass().getDeclaredField("manualUpdateRequested");manual.setAccessible(true);
        Field dialog=activity.getClass().getDeclaredField("updateDialog");dialog.setAccessible(true);
        runOnMainSync(() -> {try{manual.setBoolean(activity,true);finish.invoke(activity,current,false);}catch(Exception e){throw new AssertionError(e);}});
        dom("document.querySelector('#update-status').textContent.indexOf('up to date')>=0","Manual check can report the installed version is current");
        AtomicReference<String> action=new AtomicReference<>();
        runOnMainSync(() -> {try{finish.invoke(activity,newer,false);AlertDialog offer=(AlertDialog)dialog.get(activity);if(offer!=null&&offer.isShowing()){action.set(offer.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());offer.dismiss();}}catch(Exception e){throw new AssertionError(e);}});
        check("Open GitHub download".equals(action.get()),"Newer release offers a user-controlled download");
        runOnMainSync(() -> {try{finish.invoke(activity,newer,false);}catch(Exception e){throw new AssertionError(e);}});
        check(!((AlertDialog)dialog.get(activity)).isShowing(),"Returning to the app does not repeat an already offered update");
        js("document.querySelector('#sources-dialog').close();");
    }
    private void waitForPhoto() throws Exception {
        long deadline=SystemClock.uptimeMillis()+8000;
        String ready="(function(){var i=document.querySelector('#detail .place-photo-image');return i&&i.complete&&i.naturalWidth>0;})()";
        while(!"true".equals(js(ready))&&SystemClock.uptimeMillis()<deadline)Thread.sleep(100);
        dom(ready,"Selected place photo decodes from the APK while offline");
        dom("document.querySelector('#detail .place-photo figcaption').textContent.indexOf('Photo:')>=0&&document.querySelectorAll('#detail .place-photo a').length===2","Photo author and licence links are shown");
    }
    private boolean liveUpdateCheck() throws Exception {
        Method online=activity.getClass().getDeclaredMethod("isOnline");online.setAccessible(true);
        long deadline=SystemClock.uptimeMillis()+45000;
        while(!Boolean.TRUE.equals(online.invoke(activity))&&SystemClock.uptimeMillis()<deadline)Thread.sleep(500);
        check(Boolean.TRUE.equals(online.invoke(activity)),"Android reports a validated internet connection");
        js("document.querySelector('#about').click();document.querySelector('#check-update').click();");
        String received="/^(No Android release|You're up to date|Version [0-9.]+ is available|Could not check for updates)/.test(document.querySelector('#update-status').textContent)";
        deadline=SystemClock.uptimeMillis()+25000;
        while(!"true".equals(js(received))&&SystemClock.uptimeMillis()<deadline)Thread.sleep(250);
        check("true".equals(js(received)),"Live GitHub check completes with feedback: "+js("document.querySelector('#update-status').textContent"));
        if("true".equals(js("document.querySelector('#update-status').textContent.indexOf('Could not check for updates')===0"))){
            HttpsURLConnection probe=(HttpsURLConnection)new URL("https://api.github.com/repos/AscendesShady/Bangladesh-Affairs/releases?per_page=20").openConnection();
            try{
                probe.setConnectTimeout(5000);probe.setReadTimeout(5000);probe.setRequestProperty("User-Agent","Bangladesh-Affairs-Android");probe.setRequestProperty("Accept","application/vnd.github+json");
                int code=probe.getResponseCode();String remaining=probe.getHeaderField("X-RateLimit-Remaining");
                check((code==403&&"0".equals(remaining))||code==429||(code>=500&&code<=599),"Remote GitHub outage or quota confirmed: HTTP "+code+", quota="+remaining);
            }finally{probe.disconnect();}
            return false;
        }
        return true;
    }
    private void event(final long down,final int action,final float[][] points) {
        final MotionEvent.PointerProperties[] properties=new MotionEvent.PointerProperties[points.length];final MotionEvent.PointerCoords[] coords=new MotionEvent.PointerCoords[points.length];
        for(int i=0;i<points.length;i++){properties[i]=new MotionEvent.PointerProperties();properties[i].id=i;properties[i].toolType=MotionEvent.TOOL_TYPE_FINGER;coords[i]=new MotionEvent.PointerCoords();coords[i].x=points[i][0];coords[i].y=points[i][1];coords[i].pressure=1;coords[i].size=0.1f;}
        runOnMainSync(new Runnable(){@Override public void run(){MotionEvent event=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,points.length,properties,coords,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);web.dispatchTouchEvent(event);event.recycle();}});
    }
    private void pageSwipe() throws Exception {
        // Supply scroll room when the tablet overview already fits the viewport.
        js("var room=document.createElement('div');room.id='native-scroll-room';room.style.height=innerHeight+'px';document.body.appendChild(room);document.querySelector('#map').scrollIntoView({block:'center'});");Thread.sleep(300);
        JSONArray bounds=new JSONArray(js("(function(){var r=document.querySelector('#map').getBoundingClientRect();return [r.left+r.width*0.55,r.top+r.height*0.5,devicePixelRatio];})()"));
        float x=(float)bounds.getDouble(0),y=(float)bounds.getDouble(1),ratio=(float)bounds.getDouble(2);long down=SystemClock.uptimeMillis();
        js("window.nativeBeforeScroll=scrollY;window.nativeBeforeMap=document.querySelector('#geography').getAttribute('transform');");
        event(down,MotionEvent.ACTION_DOWN,new float[][]{{x*ratio,(y+50)*ratio}});
        for(int i=1;i<=8;i++){event(down,MotionEvent.ACTION_MOVE,new float[][]{{x*ratio,(y+50-i*12.5f)*ratio}});Thread.sleep(45);}
        event(down,MotionEvent.ACTION_UP,new float[][]{{x*ratio,(y-50)*ratio}});Thread.sleep(500);
        dom("scrollY>window.nativeBeforeScroll+30","Native one-finger swipe scrolls the page past the map");
        dom("document.querySelector('#geography').getAttribute('transform')===window.nativeBeforeMap","Native one-finger swipe leaves the map unchanged");
        js("document.querySelector('#native-scroll-room').remove();");
    }
    private void pinch() throws Exception {
        js("document.querySelector('#map').scrollIntoView({block:'center'});");Thread.sleep(300);
        JSONArray bounds=new JSONArray(js("(function(){var r=document.querySelector('#map').getBoundingClientRect();return [r.left+r.width*0.55,r.top+r.height*0.48,devicePixelRatio];})()"));
        float x=(float)bounds.getDouble(0),y=(float)bounds.getDouble(1),ratio=(float)bounds.getDouble(2);long down=SystemClock.uptimeMillis();
        event(down,MotionEvent.ACTION_DOWN,new float[][]{{(x-35)*ratio,y*ratio}});
        event(down,MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new float[][]{{(x-35)*ratio,y*ratio},{(x+35)*ratio,y*ratio}});
        for(int i=1;i<=8;i++){float distance=35+i*4;event(down,MotionEvent.ACTION_MOVE,new float[][]{{(x-distance)*ratio,y*ratio},{(x+distance)*ratio,y*ratio}});Thread.sleep(45);}
        event(down,MotionEvent.ACTION_POINTER_UP|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new float[][]{{(x-67)*ratio,y*ratio},{(x+67)*ratio,y*ratio}});
        js("window.nativeAfterPinch=document.querySelector('#geography').getAttribute('transform');");
        event(down,MotionEvent.ACTION_MOVE,new float[][]{{(x-40)*ratio,(y-20)*ratio}});Thread.sleep(100);
        dom("document.querySelector('#geography').getAttribute('transform')===window.nativeAfterPinch","Lifting one finger stops native map dragging");
        event(down,MotionEvent.ACTION_UP,new float[][]{{(x-40)*ratio,(y-20)*ratio}});Thread.sleep(300);
        dom("document.querySelector('#geography').transform.baseVal.consolidate().matrix.a>1.3","Native two-finger pinch zooms the map");
        dom("Math.abs(visualViewport.scale-1)<0.01","Pinch does not zoom the page");
        js("window.nativePanStart={scroll:scrollY,m:document.querySelector('#geography').transform.baseVal.consolidate().matrix};");
        down=SystemClock.uptimeMillis();
        event(down,MotionEvent.ACTION_DOWN,new float[][]{{(x-35)*ratio,y*ratio}});
        event(down,MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new float[][]{{(x-35)*ratio,y*ratio},{(x+35)*ratio,y*ratio}});
        for(int i=1;i<=8;i++){event(down,MotionEvent.ACTION_MOVE,new float[][]{{(x-35+i*3)*ratio,(y+i*2)*ratio},{(x+35+i*3)*ratio,(y+i*2)*ratio}});Thread.sleep(45);}
        event(down,MotionEvent.ACTION_POINTER_UP|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new float[][]{{(x-11)*ratio,(y+16)*ratio},{(x+59)*ratio,(y+16)*ratio}});
        event(down,MotionEvent.ACTION_UP,new float[][]{{(x-11)*ratio,(y+16)*ratio}});Thread.sleep(300);
        dom("(function(){var m=document.querySelector('#geography').transform.baseVal.consolidate().matrix,p=window.nativePanStart.m;return Math.abs(m.a-p.a)<0.01&&m.e>p.e+10&&m.f>p.f+10;})()","Native two-finger swipe pans the map without changing zoom");
        dom("scrollY===window.nativePanStart.scroll","Native map gestures do not scroll the page");
    }
    @Override public void onStart() {
        Bundle result=new Bundle();
        try {
            Intent launch=getTargetContext().getPackageManager().getLaunchIntentForPackage("bd.affairs.offline");launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);activity=startActivitySync(launch);
            runOnMainSync(new Runnable(){@Override public void run(){web=find(activity.findViewById(android.R.id.content));}});
            check(web!=null,"Native WebView created");waitForMap();
            check(!web.getDefaultFocusHighlightEnabled(),"Native WebView does not paint a focus rectangle over the map");
            if(verifyOnline){boolean live=liveUpdateCheck();result.putString("stream",live?"Live GitHub check passed on Android.\n":"GitHub service quota/outage confirmed; Android retry feedback verified.\n");finish(Activity.RESULT_OK,result);return;}
            if(verifyColdSaved)dom("JSON.parse(localStorage.getItem('ba-saved')||'[]').indexOf('fact-1')>=0","Saved cards survive a cold process restart");
            updateChecks();
            dom("document.querySelectorAll('.district').length===64","64 districts render from APK");
            dom("document.querySelector('#app-recovery').hidden","No startup error");
            dom("!document.querySelector('#install')&&!document.querySelector('link[rel=manifest]')","Website installer removed");
            dom("document.documentElement.scrollWidth<=innerWidth+1","Native layout fits the screen width");
            dom("(function(){var picker=document.querySelector('#map-layer-select');return picker.getBoundingClientRect().height>=48||Array.from(document.querySelectorAll('[data-layer]')).every(function(b){return b.getBoundingClientRect().height>=44;});})()","Native map controls have large touch targets");
            dom("document.querySelector('#map').getBoundingClientRect().top<390","Map appears early on screen");
            dom("innerWidth<768||innerHeight<500||(function(){var m=document.querySelector('.map-card').getBoundingClientRect(),r=document.querySelector('.explore-panel').getBoundingClientRect();return r.left>=m.right-2&&Math.abs(m.top-r.top)<2;})()","Tablet map and details use separate columns");
            js("document.querySelector('#directory [data-district=Dhaka]').click();");dom("document.querySelector('#detail h2').textContent==='Dhaka'","District detail opens");
            js("var focusedDistrict=document.querySelector('.district[aria-label^=\"Dhaka district,\"]');focusedDistrict.focus();");
            dom("getComputedStyle(focusedDistrict).outlineStyle==='none'&&parseFloat(getComputedStyle(focusedDistrict).strokeWidth)>=3","District focus uses its border without a rectangular box");
            runOnMainSync(() -> web.requestFocus());
            js("document.querySelector('[data-layer=gi]').click();var focusedMarker=document.querySelector('.marker');focusedMarker.focus();");
            Thread.sleep(150);
            dom("getComputedStyle(focusedMarker).outlineStyle==='none'&&parseFloat(getComputedStyle(focusedMarker.querySelector('circle')).strokeWidth)>=4","Region marker focus follows its circle without a rectangular box: "+js("JSON.stringify({outline:getComputedStyle(focusedMarker).outlineStyle,stroke:getComputedStyle(focusedMarker.querySelector('circle')).strokeWidth,active:document.activeElement===focusedMarker,documentFocus:document.hasFocus()})"));
            js("document.querySelector('[data-layer=districts]').click();document.querySelector('#directory [data-district=Dhaka]').click();");
            dom("getComputedStyle(focusedDistrict).fill==='rgb(192, 215, 176)'","Selected district retains its division colour");
            js("document.querySelector('[data-tab=facts]').click();");dom("document.querySelectorAll('.fact-card').length===91","91 facts render offline");
            js("var save=document.querySelector('[data-save=\"fact-1\"]');if(save.getAttribute('aria-pressed')!=='true')save.click();");dom("JSON.parse(localStorage.getItem('ba-saved')).indexOf('fact-1')>=0","Save card on device");
            js("document.querySelector('[data-tab=syllabus]').click();");dom("document.querySelectorAll('.syllabus-card').length===14","14 syllabus topics");
            dom("Array.from(document.querySelectorAll('.source-images img')).every(function(i){return i.complete&&i.naturalWidth>0;})","Original images bundled");
            dom("document.fonts.check('16px AtlasBangla')","Bengali font bundled");
            js("document.querySelector('[data-tab=map]').click();document.querySelector('[data-layer=gi]').click();");dom("document.querySelectorAll('.directory-item').length===64","64 GI records offline");
            dom("document.querySelectorAll('#directory .place-thumb').length===64","All GI products have compact offline thumbnails");
            js("document.querySelector('#directory [data-record=\"gi-1\"]').click();");waitForPhoto();
            dom("getComputedStyle(document.querySelector('.product-photo img')).objectFit==='contain'","Product photo keeps the entire item visible");
            js("document.querySelector('#directory [data-record=\"gi-16\"]').click();");waitForPhoto();
            dom("document.querySelector('.photo-context').textContent.indexOf('Representative image.')===0","Representative GI photo is visibly identified");
            js("document.querySelector('[data-layer=communities]').click();");dom("document.querySelectorAll('.directory-item').length===20","20 community profiles offline");
            js("document.querySelector('[data-layer=places]').click();document.querySelector('#clear').click();");dom("document.querySelectorAll('.directory-item').length===32","32 historic and important places offline");
            dom("document.querySelectorAll('#directory .place-thumb').length===32","Place directory has compact photo thumbnails");
            js("var placeType=document.querySelector('#place-type');placeType.value='parks';placeType.dispatchEvent(new Event('change'));");dom("document.querySelectorAll('.directory-item').length===5&&document.querySelectorAll('.marker').length===5","Five udyans and gardens on the native map");
            js("document.querySelector('.marker').dispatchEvent(new MouseEvent('click',{bubbles:true}));");dom("document.querySelector('#detail h2').textContent==='Nearby places'&&document.querySelectorAll('#detail [data-record]').length===5","Overlapping native park markers offer all nearby places");
            js("document.querySelector('#directory [data-record=\"place-30\"]').click();");dom("document.querySelector('#detail h2').textContent==='Suhrawardy Udyan'","Historic park detail opens offline");waitForPhoto();
            js("placeType.value='mosques';placeType.dispatchEvent(new Event('change'));");dom("document.querySelectorAll('.directory-item').length===9&&document.querySelectorAll('.marker').length===9","Nine historic mosques on the native map");
            js("document.querySelector('#directory [data-record=\"place-22\"]').click();");dom("document.querySelector('#detail h2').textContent==='Bagha Mosque'","Historic mosque detail opens offline");waitForPhoto();
            js("document.querySelector('[data-layer=history]').click();var s=document.querySelector('#timeline-slider');s.value=0;s.dispatchEvent(new Event('input',{bubbles:true}));");dom("document.querySelector('#timeline-date').textContent.indexOf('3rd century')>=0","First history stop");
            js("var s=document.querySelector('#timeline-slider');s.value=23;s.dispatchEvent(new Event('input',{bubbles:true}));");dom("document.querySelector('#timeline-date').textContent.indexOf('June 2026')>=0","Last history stop");
            js("document.body.setAttribute('data-orientation-proof','kept');");
            final int orientation=activity.getResources().getConfiguration().orientation;
            runOnMainSync(new Runnable(){@Override public void run(){activity.setRequestedOrientation(orientation==Configuration.ORIENTATION_PORTRAIT?ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE:ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);}});Thread.sleep(1200);
            dom("document.body.getAttribute('data-orientation-proof')==='kept'","Rotation retains the loaded document");
            dom("document.querySelector('#timeline-date').textContent.indexOf('June 2026')>=0","Rotation retains the chosen history stop");
            dom("document.documentElement.scrollWidth<=innerWidth+1","Rotated layout fits screen");
            runOnMainSync(new Runnable(){@Override public void run(){activity.setRequestedOrientation(orientation==Configuration.ORIENTATION_PORTRAIT?ActivityInfo.SCREEN_ORIENTATION_PORTRAIT:ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);}});Thread.sleep(1200);
            js("document.querySelector('[data-layer=districts]').click();document.querySelector('#clear').click();");pageSwipe();pinch();
            js("document.querySelector('#zoom-reset').click();document.querySelector('#about').click();");dom("document.querySelector('#sources-dialog').open","Source notes open");
            runOnMainSync(new Runnable(){@Override public void run(){activity.onBackPressed();}});Thread.sleep(300);dom("!document.querySelector('#sources-dialog').open","Android Back closes dialog");
            js("document.body.setAttribute('data-native-old-document','1');location.reload();");waitForMap();dom("JSON.parse(localStorage.getItem('ba-saved')).indexOf('fact-1')>=0","Saved progress survives native reload");
            dom("document.querySelector('#map-loading').hidden&&document.querySelector('#app-recovery').hidden","Offline reload completes");
            result.putString("stream",checks+" native Android checks passed with networking disabled.\n");result.putInt("checks",checks);finish(Activity.RESULT_OK,result);
        } catch(Throwable error){result.putString("stream","FAILED after "+checks+" checks: "+error.toString()+"\n");android.util.Log.e("BangladeshAffairsQA","FAILED",error);finish(Activity.RESULT_CANCELED,result);}
    }
}
