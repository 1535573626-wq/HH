// House Hero • one rig in decimetres, origin at mid-height. +Z looks at player.
// Bake combinations so preview, wardrobe and recap can all use one draw hierarchy.
import {shape, save, box, cushion, oval, sparkle, pearl, steel, cyan, blue, gold, orange, cream, walnut, silver, both} from "./mesh.mjs";
const {sin,cos,PI}=Math;
const soft=(c,p,d,r=[],k=.73,n=12)=>shape(c,p,d,r,k,n);
const black=0x151932;
const suits=[
  [0x47f5cb,0xeaf8ff,0x17385a],
  [0x62ccff,0x2864df,0x192661],
  [0xffce4a,0xff8b28,0x402349],
  [0xff791c,0x432966,0x23183d],
  [0xabedff,0xfdfffe,0x455aba],
  [0xff6077,0xffecdb,0x7c284e]
];
const styles=[0x272442,0x964229,0x533785,0x164a68];
function face(i,trim) {
  const hair=styles[i], skin=0xffc699;
  soft(skin,[0,1.143,0],[1.02,.91,.922],[],.84,28);
  soft(hair,[0,1.345,-.061],[1.105,.805,1.01],[],.84,24);
  for(const a of both){
    soft(skin,[a*.498,1.084,0],[.18,.24,.156]);
    soft(trim,[a*.536,1.004,.059],[.068,.082,.049]);
    soft(black,[a*.198,1.104,.439],[.112,.182,.058],[0,a*.27],.86,20);
    soft(pearl,[a*.198-.012,1.14,.469],[.041,.049,.021]);
    soft(hair,[a*.206,1.249,.411],[.125,.036,.043],[0,a*.4,-a*.18]);
    soft(0xff907f,[a*.298,1.005,.379],[.145,.062,.037],[0,a*.55]);
    soft(hair,[a*.469,1.284,.14],[.13,.335,.23],[.18,0,-a*.2]);
  }
  for(let j=-3;j<=3;j++) soft(0x883341,[.024*j,.947+.0031*j*j,.44+.001*j*j],[.034,.032,.035],[],1,8);
  if(i===0){
    for(let j=0;j<6;j++)soft(hair,[-.343+j*.134,1.479+.05*sin(j),.309],[.217,.47-.03*j,.31],[.12,0,-.65+j*.114]);
    soft(hair,[-.11,1.708,.064],[.145,.29,.13],[.2,0,-.62]);
  } else if(i===1) {
    for(const a of both){
      soft(trim,[a*.41,1.53,-.08],[.23,.21,.28]);
      soft(hair,[a*.52,1.681,-.135],[.456,.45,.467],[],.95,18);
      for(let j=0;j<3;j++)soft(hair,[a*(.133+j*.124),1.51-j*.06,.365-j*.036],[.215,.344,.218],[0,0,a*(.85-j*.18)]);
    }
  } else if(i===2) {
    for(const a of both){
      soft(hair,[a*.441,1.126,-.124],[.32,.83,.65],[0,0,a*.178],.66,18);
      for(let j=0;j<2;j++)soft(trim,[a*.452,1.274+j*.062,.284],[.15,.036,.065],[0,a*.4,a*.33]);
    }
    for(let j=-2;j<=2;j++)soft(hair,[j*.153,1.46,.371-(j*j)*.019],[.22,.305,.193],[0,j*.18,.12],.53);
  } else {
    for(let j=0;j<10;j++)soft(hair,[.396*cos(j*.628),1.492+.056*cos(j*3),.352*sin(j*.628)],[.38,.38,.34],[],.95,16);
    soft(trim,[0,1.323,0],[1.098,.119,1.032],[],.98,24);
    sparkle([0,1.334,.531],.109);
  }
}

for(let hair=0;hair<4;hair++)for(const [i,[trim,jacket,dark]] of suits.entries()){
  face(hair,trim);
  // Funnel collar, technical jacket, zipper and cross-body utility pouch.
  soft(0xf7ae86,[0,.703,0],[.431,.248,.422]);
  soft(dark,[0,-.38,0],[.736,.424,.526]);
  soft(jacket,[0,.201,0],[.814,.916,.571],[],.66,20);
  soft(trim,[0,.601,-.034],[.838,.315,.676],[],.85,20);
  soft(dark,[0,.638,.086],[.548,.176,.524]);
  soft(dark,[0,-.212,0],[.824,.14,.599],[],.49);
  for(let j=0;j<3;j++)box(trim,[-.198,.276-.066*j,.279],[.19,.034,.046],[0,-.26,.35]);
  for(const a of both)box(trim,[a*.312,-.036,.23],[.052,.202,.054],[0,a*.47,-a*.52]);
  box(trim,[0,-.21,.297],[.228,.126,.044]);
  box(dark,[0,.187,.281],[.026,.593,.029]);
  box(silver,[0,.406,.311],[.054,.127,.029]);
  soft(dark,[.218,.248,.264],[.197,.19,.059],[0,.29],.38);
  if(i===3){
    soft(trim,[.22,.253,.3],[.154,.115,.043]);
    for(const a of both)soft(black,[.22+a*.036,.261,.323],[.028,.032,.014]);
    for(const a of both)soft(trim,[a*.297,.568,.251],[.204,.208,.115],[0,a*.21,a*.64],.4);
  }else sparkle([.222,.254,.299],.143);
  for(const a of both){
    // Sleeve and cuff seams follow the same muscle centres as RecapFigure.
    soft(jacket,[a*.475,.316,0],[.326,.566,.398],[0,0,a*.39]);
    soft(trim,[a*.46,.424,.006],[.343,.281,.414],[0,0,a*.39]);
    soft(dark,[a*.618,-.025,.049],[.296,.483,.33],[-.23,0,a*.373]);
    soft(jacket,[a*.612,.006,.067],[.31,.287,.35],[-.23,0,a*.373]);
    soft(trim,[a*.687,-.173,.123],[.351,.148,.37],[0,0,a*.31],.38);
    soft(dark,[a*.725,-.334,.157],[.292,.328,.297],[0,0,a*.21]);
    soft(trim,[a*.728,-.299,.273],[.242,.223,.113]);
    soft(jacket,[a*.605,-.321,.233],[.104,.171,.132],[0,0,-a*.21]);
    for(let j=-1;j<=1;j++)soft(pearl,[a*.728+j*.071,-.431,.231],[.065,.091,.097],[],.49,8);
    soft(dark,[a*.239,-.771,0],[.365,.811,.414],[0,0,a*.101]);
    soft(trim,[a*.397,-.701,.051],[.066,.396,.21],[0,0,a*.101]);
    soft(jacket,[a*.245,-.751,.169],[.269,.341,.093],[0,0,a*.101],.43);
    soft(dark,[a*.293,-1.218,0],[.323,.531,.344],[0,0,a*.098]);
    soft(trim,[a*.302,-1.3,0],[.34,.112,.371]);
    for(let j=0;j<2;j++)box(trim,[a*.291,-1.149-j*.081,.158],[.184,.041,.032],[0,.05,a*.21]);
    soft(jacket,[a*.316,-1.48,.03],[.419,.323,.497]);
    soft(trim,[a*.332,-1.56,.145],[.463,.267,.711],[0,a*.16]);
    soft(pearl,[a*.334,-1.679,.147],[.478,.124,.727],[0,a*.16],.34);
    for(let j=0;j<2;j++) box(pearl,[a*.338,-1.436-j*.033,.223+j*.091],[.244,.041,.051],[0,a*.16]);
  }
  save("runner"+hair+"_"+i,[]);
}
// Hand tools, miniature room surfaces.
for(const a of both){
  box(steel,[a*.68,0,0],[.082,1.58,.182]);
  box(pearl,[0,a*.752,0],[1.44,.081,.181]);
  box(a<0?0x5ecdeb:0x509bfb,[a*.327,0,0],[.628,1.41,.067]);
  box(pearl,[a*.338,.251,.061],[.446,.046,.02],[0,0,.9]);
}
box(pearl,[0,0,.056],[.066,1.49,.082]);
sparkle([.43,-.35,.102],.319);
save("window",[.085,-.39,0]);
for(const a of both)for(const b of both)box(steel,[a*.701,-.365,b*.429],[.133,.862,.139],[b*.082,0,-a*.085]);
cushion(walnut,[0,.046,0],[1.91,.191,1.24]);
box(0xffbd76,[0,.147,0],[1.89,.089,1.21]);
sparkle([.672,.45,.253],.41);
save("table",[.44,-.56,0]);
for(let i=0;i<5;i++)for(let j=0;j<2;j++)
  box([0xfeb46d,0xe18443,0xffd58b,0xeb9950][(i+2*j)%4],[j-.5,0,i*.401-.8],[.982,.16,.392]);
sparkle([.66,.39,-.27],.46);
save("floor",[.63,-.55,0]);
for(let i=-5;i<=5;i++)soft(i%2?gold:cream,[i*.092,-.68,0],[.13,.62,.25],[0,0,i*.054],.27);
box(orange,[0,-.359,0],[.977,.232,.355]);
soft(silver,[0,.26,0],[.115,1.29,.12]);
soft(cyan,[0,.87,0],[.17,.452,.164]);
save("broom",[.28,-.47,-.45]);
cushion(steel,[0,-.673,0],[1.45,.462,.94]);
soft(cyan,[0,-.695,.399],[1.41,.367,.342]);
box(pearl,[0,-.484,.043],[1.481,.171,.833]);
soft(steel,[0,.145,-.091],[.452,1.23,.499],[-.21]);
soft(0x63b6ff,[0,.04,.133],[.398,.801,.315],[-.21],.45);
soft(pearl,[0,.454,.075],[.482,.198,.354],[-.21]);
box(cyan,[0,.477,.263],[.226,.057,.029]);
soft(silver,[0,.836,-.246],[.113,.628,.123],[-.21]);
box(steel,[0,1.106,-.368],[.63,.141,.249]);
save("washer",[.29,-.52,-.082]);
for(let i=0;i<3;i++) cushion([blue,cyan,0x8effdd][i],[0,i*.204,0],[1.33,.283,1.07],[0,i*.13]);
sparkle([.52,.69,.09],.31);
save("cloth",[.48,-.66,0]);
