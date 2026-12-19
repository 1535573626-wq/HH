// "Daybreak Relay" — original 8-bar loop. No samples or external synthesizers.
// Render beyond the last bar and fold every tail into the head of the loop.
import {mkdirSync,writeFileSync} from "node:fs";
const dir=new URL("../app/src/main/res/raw/",import.meta.url);
mkdirSync(dir,{recursive:true});
const rate=24000, beat=.6, size=Math.round(beat*32*rate), tau=Math.PI*2;
const tracks=[new Float32Array(size),new Float32Array(size)];
const {sin,exp,sqrt,min}=Math;
function note(start,n,d,g,pan,type) {
  const f=440*2**((n-69)/12), length=d*beat, first=Math.round(start*beat*rate);
  for(let i=0;i<rate*length;i++) {
    const t=i/rate,p=tau*t*f,x=t/length;
    const tone=type==="air" ?
      (sin(p)+.68*sin(1.003*p)+.15*sin(2*p))*sin(Math.PI*x)**2*.54 :
      type==="bass" ? (sin(p)+.24*sin(2*p))*exp(-2*x)*min(1,65*t) :
      type==="kick" ? sin(tau*(53*t+2*(1-exp(-34*t))))*exp(-16*t) :
      (sin(p+exp(-7*t)*.85*sin(2*p))+.14*sin(3*p)+.15*sin(1.005*p))*exp(-4.6*t);
    const v=g*tone*min(1,t*150,(length-t)*26);
    for(let ch=0;ch<2;ch++) {
      const j=(first+i)%size;
      tracks[ch][j]+=v*sqrt(.5+(ch?pan:-pan)*.5);
      if(type==="bell") {
        tracks[ch][(j+Math.round(rate*beat*(ch?.75:1.5)))%size]+=v*(ch?.21:.14);
      }
    }
  }
}
const harmony=[[38,54,57,61,64],[45,52,56,59,61],[42,52,57,61,64],[40,52,56,59,66],
  [38,54,57,61,64],[37,52,56,59,64],[35,50,54,57,61],[40,50,56,59,66]];
const melody=[[0,73],[.75,76],[1.5,81],[2.75,80],[4.5,76],[5.25,73],[6,71],
  [8,69],[9.5,73],[10.25,76],[12,71],[13.5,68],[15,69],[16,73],[16.75,76],
  [17.5,81],[18.75,85],[20.5,83],[21.5,80],[22,76],[24,78],[25.25,76],
  [26,73],[27.5,69],[28,71],[30,68],[31.5,69]];
for(const [bar,[bass,...chord]] of harmony.entries()) {
  const t=4*bar;
  chord.forEach((pitch,j)=>note(t-.9,pitch,6,.1,(j-1.5)*.41,"air"));
  for(const step of [0,2.5]) note(t+step,bass,step?1.5:2.5,step?.23:.32,0,"bass");
  for(const step of [0,2])note(t+step,33,.6,.19,0,"kick");
  [2,0,3,1].forEach((j,k)=>note(t+k+.5,chord[j]+12,1,.082,(k%2?1:-1)*.45,"bell"));
}
for(const [t,n] of melody)note(t,n,2,.235,.11*sin(t),"bell");
const bytes=Buffer.alloc(44+4*size);
bytes.write('RIFF');bytes.writeUInt32LE(bytes.length-8,4);bytes.write('WAVEfmt ',8);
bytes.writeUInt32LE(16,16);bytes.writeUInt16LE(1,20);bytes.writeUInt16LE(2,22);
bytes.writeUInt32LE(rate,24);bytes.writeUInt32LE(rate*4,28);bytes.writeUInt16LE(4,32);
bytes.writeUInt16LE(16,34);bytes.write('data',36);bytes.writeUInt32LE(bytes.length-44,40);
for(let i=0;i<size;i++)for(let ch=0;ch<2;ch++)
  bytes.writeInt16LE(Math.round(30000*Math.tanh(1.4*tracks[ch][i])),44+i*4+ch*2);
writeFileSync(new URL("daybreak.wav",dir),bytes);
