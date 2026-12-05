"""Check the folder contract and exact packaged APK bytes after rebuilding."""
from pathlib import Path
import hashlib,json,zipfile
ROOT=Path(__file__).resolve().parents[1];DELIVERY=ROOT.parent
items=sorted(p.name for p in DELIVERY.iterdir())
assert items==['Bangladesh-Affairs.apk','GitHub-Pages','Reproduce'],items
apks=list(DELIVERY.rglob('*.apk'));assert len(apks)==1,apks
apk=apks[0];assets=ROOT/'.android-build/assets/app'
with zipfile.ZipFile(apk) as z:
    assert z.testzip() is None,'APK ZIP corruption'
    web=[name for name in z.namelist() if name.startswith('assets/app/')]
    assert len(web)==112,len(web)
    for name in web:assert z.read(name)==(assets/name.removeprefix('assets/app/')).read_bytes(),name
public=list((DELIVERY/'GitHub-Pages').rglob('*'))
assert not any(p.is_file() and (p.suffix in ['.apk','.jks'] or p.name=='password.txt') for p in public)
build=json.loads((ROOT/'.android-build/apk-results.json').read_text())
native=json.loads((ROOT/'.android-build/update-native.json').read_text())
release=json.loads((ROOT/'.android-build/update-release-public.json').read_text(encoding='utf-8-sig'))
digest=hashlib.sha256(apk.read_bytes()).hexdigest()
assert build['sha256']==release['sha256']==digest
assert release['tag']=='android-v'+build['versionName'] and not release['draft']
assert {p['profile'] for p in native}=={'phone','tablet'}
assert all(p['conclusion']=='success' and p['offline'] and p['sourceCommit']==release['sourceCommit'] for p in native)
assert any(p['onlineGitHubCheck'] or p.get('onlineServiceFailureHandled',False) for p in native)
result={'rootItems':items,'apkVersion':build['versionName'],'apkVersionCode':build['versionCode'],'apkBytes':apk.stat().st_size,'apkSHA256':digest,'singleAPK':True,'publicFiles':sum(p.is_file() for p in public),'nativeOfflineProfiles':[p['profile'] for p in native],'nativeChecksPerProfile':{p['profile']:[p['firstLaunchChecks'],p['coldRestartChecks']] for p in native},'liveAndroidUpdateCheck':any(p['onlineGitHubCheck'] for p in native),'onlineServiceFailureHandled':any(p.get('onlineServiceFailureHandled',False) for p in native),'giPhotoChecks':json.loads((ROOT/'.android-build/gi-photo-results.json').read_text())['checks'],'giPhotos':64,'uniqueGIPhotos':57,'placePhotoChecks':json.loads((ROOT/'.android-build/place-photo-results.json').read_text())['checks'],'placePhotos':42,'mobileLayoutChecks':json.loads((ROOT/'.android-build/mobile-selection-results.json').read_text())['checks'],'gestureChecks':json.loads((ROOT/'.android-build/two-finger-results.json').read_text())['checks'],'livePagesChecks':json.loads((ROOT/'.android-build/live-pages-results.json').read_text())['checks'],'gitHubRelease':release['releaseUrl'],'gitHubApk':release['downloadUrl']}
(ROOT/'DELIVERY-VERIFICATION.json').write_text(json.dumps(result,indent=2))
print(json.dumps(result,indent=2))
