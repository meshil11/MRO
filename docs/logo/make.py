# Builds the DO CAR logo SVGs and the Android launcher icon from the same paths.
from pathlib import Path
D="M29,24H53C72,24 86,37 86,54C86,71 72,84 53,84H29C27,84 26,83 26,81V27C26,25 27,24 29,24Z"
ROAD="M36,84L46,40H54L60,84Z"
DASH="M49,45h2l0.3,6h-2.6zM48.4,56h3.2l0.5,9h-4.2zM47.5,70h5l0.8,14h-6.6z"
GOLD=[("0","#FFE3A6"),("0.5","#E0A84E"),("1","#A86F22")]
BG=[("0","#1C3028"),("1","#070C0A")]
def grad(i,stops,x2,y2):
    s="".join(f'<stop offset="{o}" stop-color="{c}"/>' for o,c in stops)
    return f'<linearGradient id="{i}" gradientUnits="userSpaceOnUse" x1="20" y1="18" x2="{x2}" y2="{y2}">{s}</linearGradient>'
defs=f'<defs>{grad("g",GOLD,88,92)}{grad("b",BG,100,108)}</defs>'
mark=f'<path fill="url(#g)" d="{D}"/><path fill="#0B1310" d="{ROAD}"/><path fill="#F7F1E3" d="{DASH}"/>'
icon=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="1024" height="1024">{defs}<rect width="108" height="108" rx="24" fill="url(#b)"/>{mark}</svg>'
letters=('<g fill="none" stroke="#F7F1E3" stroke-width="7" stroke-linejoin="round" stroke-linecap="round">'
 '<path d="M128,36V72H140C152,72 160,65 160,54S152,36 140,36Z"/><ellipse cx="190" cy="54" rx="17" ry="18"/></g>'
 '<g fill="none" stroke="#E0A84E" stroke-width="7" stroke-linejoin="round" stroke-linecap="round">'
 '<path d="M258,41C254,37.5 250,36 245,36C234,36 227,44 227,54S234,72 245,72C250,72 254,70.5 258,67"/>'
 '<path d="M269,72L284,36L299,72M275,60H293"/><path d="M312,72V36H325C332,36 337,40 337,46.5S332,57 325,57H312M325,57L338,72"/></g>')
logo=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 370 108" width="1850" height="540">{defs}<rect width="370" height="108" rx="20" fill="#0B1310"/>{mark}{letters}</svg>'
Path("docar-icon.svg").write_text(icon); Path("docar-logo.svg").write_text(logo)
def g(name,stops):
    items="".join(f'<item android:offset="{o}" android:color="{c}"/>' for o,c in stops)
    return f'<aapt:attr name="android:fillColor"><gradient android:type="linear" android:startX="20" android:startY="18" android:endX="88" android:endY="92">{items}</gradient></aapt:attr>'
ns='xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108"'
res=Path("../../daw/app/src/main/res")
(res/"drawable/icon_back.xml").write_text(f'<vector {ns}><path android:pathData="M0,0h108v108h-108z">{g("b",BG)}</path></vector>\n')
(res/"drawable/icon_mark.xml").write_text(f'<vector {ns}><path android:pathData="{D}">{g("g",GOLD)}</path><path android:fillColor="#0B1310" android:pathData="{ROAD}"/><path android:fillColor="#F7F1E3" android:pathData="{DASH}"/></vector>\n')
(res/"mipmap-anydpi-v26").mkdir(exist_ok=True)
(res/"mipmap-anydpi-v26/icon.xml").write_text('<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android"><background android:drawable="@drawable/icon_back"/><foreground android:drawable="@drawable/icon_mark"/></adaptive-icon>\n')
(res/"drawable/icon.xml").unlink(missing_ok=True)
