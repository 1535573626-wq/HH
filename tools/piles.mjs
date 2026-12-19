// Repeated clusters share a single hierarchy and few material batches.
// Local +Y is the surface normal. Build upright previews from the same meshes.
import {strip,save,shape} from "./mesh.mjs";
const {sin,cos,PI,pow}=Math;
const shades=[0xffc735,0xd74417,0xff8d16,0xaa2616,0xe2a224,0xb2bd44];
const ribbons=[0x4ceeff,0xff4471,0xffdc53,0xab6df3,0x48edb7];
function pile(name,k) {
  const count=name==="leaves"?4+k:6+k;
  for(let j=0;j<count;j++) {
    const theta=2.4*j+k*.53,r=j===0?0:.5+.044*j,a=theta+.35*sin(j+k);
    const x=r*cos(theta),z=r*sin(theta);
    const h=.019+j*.036,s=(j===0?1.04:.54+.29*cos(j*3.9)**2);
    const at=(u,y,v)=>[x+s*(u*cos(a)+v*sin(a)),h+s*y,z+s*(v*cos(a)-u*sin(a))];
    if(name==="leaves") {
      const type=(j+k)%4;
      const color=shades[(j+2*k)%shades.length];
      for(const side of [-1,1]){
        const rows=[];
        for(let i=0;i<=12;i++){
          const t=i/12,u=(t-.45)*1.52;
          const width=[.34,.47,.23,.51][type]*pow(sin(PI*t),.7)*(1+.22*sin(type*3*t*PI))*(i%2?.87:1);
          const y=.32*u*u+.053*sin(t*PI+theta)+.054;
          rows.push([at(u,y,0),at(u,y+width*.24+.06*sin(PI*t)*side,width*side)]);
          if(i===3||i===5||i===7)strip(0xffce69,[[at(u,y+.009,0),at(u+.019,y+.009,0)],
            [at(u+.18,y+.035,width*.68*side),at(u+.183,y+.035,width*.68*side)]]);
        }
        strip(color,rows);
      }
      strip(0xb86324,[[-.89,.27],[-.54,.144],[0,.076],[.45,.161]].map(([u,y])=>[at(u,y,-.015),at(u,y,.015)]));
    } else if(name==="confetti"){
      const rows=[];
      for(let i=0;i<=18;i++){
        const t=i/18,b=t*PI*(1.35+(j%3)),u=(t-.5)*1.38+.17*sin(b);
        const y=.18-.167*cos(b),v=.092*sin(b*1.5);
        rows.push([at(u,y,v-.076),at(u,y+.07*sin(b),v+.076)]);
      }
      strip(ribbons[(j+k)%5],rows);
    } else if(name==="cat_hair"){
      const colors=[0xffe4b1,0xb99d8b,0x9489a5,0xfff9db];
      shape(colors[(k+j)%4],at(0,.164,0),[.62*s,.41*s,.66*s],[.14,a],1,8);
      for(let q=0;q<3;q++){
        const rows=[];
        for(let i=0;i<=12;i++){
          const t=i*.46+j,u=.405*cos(t)+.084*q,v=.31*sin(t);
          const y=.23+.187*sin(2*t+q);
          rows.push([at(u,y,v),at(u,y+.029,v+.017)]);
        }
        strip(colors[(q+1+k)%4],rows);
      }
    } else {
      const colors={
        water:[0x5abbff,0x2c97dd,0x86eaff,0x478ede],
        lava:[0x3e2533,0x511a2a,0x292236,0x803538],
        mud:[0x98471c,0x713117,0x8a4726,0x442323],
        dust:[0xe4c28d,0xa17f6b,0xd89d55,0xeac897]
      }[name];
      const y=name==="dust"?.205:.12;
      const d=[1.3*s,y*2*s,1.05*s];
      if(name==="lava")shape(0xff6112,[x,.063,z],[d[0]*1.11,.158,d[2]*1.11],[0,a],.58,8);
      const base=.021+j*.008;
      shape(colors[(k+j)%4],[x,base+y*s,z],d,[.053,a],name==="lava"?.5:.93,10);
      if(name==="water"||name==="mud")shape(name==="water"?0xe4feff:0xd7905e,[x-.21*s,base+1.91*y*s,z],[.38*s,.021,.135*s],[0,a],1,8);
    }
  }
}
for(const name of ["leaves","confetti","cat_hair","dust","water","mud","lava"]) {
  for(let i=0;i<4;i++) { pile(name,i);save(name+"_pile"+i,[]); }
  pile(name,3);save("mini_"+name,[.86,-.46,-.14]);
}
