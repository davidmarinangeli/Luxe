// The twelve pottery cups, dot by dot: which place of the wall a dot shows, what the clay or glaze is like there, and what the room does on it.
// The skin is worked out once per cup and size, fine enough for the dots it is drawn with, then bent around the cup and lit. The phone's twin can run the same text in OpenGL ES 3.
export const VERT = `#version 300 es
void main(){vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);gl_Position=vec4(p*2.-1.,0,1);}`;

/** Lays the whole skin of a cup flat, once: across all the way round, down from the rim to the foot, and under that the inside.
 *  First picture: colour, and how wet it is. Second: which way the wall leans there. */
export const BAKE = (kind: number) => `#version 300 es
precision highp float; precision highp int;
#define uKind ${kind}
uniform float uTall, uPx; uniform vec2 uSize; uniform float uSplit;
layout(location=0) out vec4 o0; layout(location=1) out vec4 o1;
const float PI=3.14159265;
#define ss smoothstep
vec3 hex(int c){return vec3(float((c>>16)&255),float((c>>8)&255),float(c&255))/255.;}
uint h1(ivec3 p){uvec3 q=uvec3(p)*uvec3(1597334673u,3812015801u,2798796415u);uint n=(q.x^q.y^q.z)*1597334673u;n^=n>>15;n*=2246822519u;n^=n>>13;return n;}
float r1(int a,int b,int c){return float(h1(ivec3(a,b,c))&0xffffffu)/16777215.;}
float gr(ivec3 i,vec3 f){uint h=h1(i);vec3 g=vec3(float(h&1023u),float((h>>10)&1023u),float((h>>20)&1023u))/511.5-1.;return dot(g,f);}
// smooth noise, about -1 to 1
float n3(vec3 p){vec3 b=floor(p),f=p-b;ivec3 i=ivec3(b);vec3 w=f*f*f*(f*(f*6.-15.)+10.);
  return 1.5*mix(mix(mix(gr(i,f),gr(i+ivec3(1,0,0),f-vec3(1,0,0)),w.x),mix(gr(i+ivec3(0,1,0),f-vec3(0,1,0)),gr(i+ivec3(1,1,0),f-vec3(1,1,0)),w.x),w.y),
    mix(mix(gr(i+ivec3(0,0,1),f-vec3(0,0,1)),gr(i+ivec3(1,0,1),f-vec3(1,0,1)),w.x),mix(gr(i+ivec3(0,1,1),f-vec3(0,1,1)),gr(i+ivec3(1,1,1),f-vec3(1,1,1)),w.x),w.y),w.z);}
// a place on the wall, laid so that noise closes on itself behind the cup; f across, g down. What is finer than a dot fades out.
vec3 P(float a,float v,float f,float g){return vec3(sin(a)*f,v*g,cos(a)*f);}
float N(float a,float v,float f,float g){float w=1.-ss(.3,.9,max(f,g)*uPx);return w<=0.?0.:w*n3(P(a,v,f,g)+vec3(f,g,3.7));}
float cloud(float a,float v,float f){return N(a,v,f,f)*.6+N(a,v,f*2.1,f*2.1)*.3+N(a,v,f*4.3,f*4.3)*.15;}
float grain(float a,float v,float f){return N(a,v,f,f)*.6+N(a,v,f*2.3,f*2.3)*.4;}
// what a running glaze leaves: fine strokes, longer than they are wide, that lean on each other
float fleck(float a,float v,float f,float l){float w=N(a,v,f*.35,f*.2)*.05;return N(a+w,v,f,f/l)*.62+N(a-w,v,f*2.4,f*2.4/l)*.42;}
// the fibres of a glaze that ran, dense and fine; [bias] says how much of the second colour there is, 0 half and half
float fib(float a,float v,float f,float l){float w=N(a,v,f*.25,f*.09)*.02;return N(a+w,v,f,f/l)*.75+N(a-w*.5,v,f*2.1,f*1.8/l)*.6;}
float weave(float n,float bias,float soft){return ss(-soft,soft,n+bias);}
float rills(float a,float v,float f){return N(a,v,f,f*.06)*.65+N(a,v,f*2.6,f*.2)*.4;}
float specks(float a,float v,float n,float r,float some,int seed){float x=a/(2.*PI)*n,y=v*n/(2.*PI)*1.05;int i=int(floor(x)),j=int(floor(y)),k=int(n);i=((i%k)+k)%k;if(r1(i,j,seed)>some)return 0.;
  float q=r*(.3+.7*r1(i,j,seed+1));vec2 c=vec2(r1(i,j,seed+2),r1(i,j,seed+3))*(1.-2.*q)+q;float d=length(fract(vec2(x,y))-c),e=max(uPx*n/(2.*PI),q*.25);return 1.-ss(q-e,q+e*.4,d*(1.+.3*r1(i,j,seed+4)));}
float off(float a,float w){float d=a-w;return d-2.*PI*floor(d/(2.*PI)+.5);}
float hash1(float a,float f){return n3(vec3(sin(a)*f,3.3,cos(a)*f)+f);}

// how far down each glaze came, 0 rim to 1 foot
float edge(float a){
  if(uKind==2)return .6+.012*hash1(a,1.6)+.004*hash1(a,7.);
  if(uKind==5)return .74-.03*sin(a+.5)+.004*hash1(a,5.);
  if(uKind==6)return .6+.02*hash1(a,1.3)+.006*hash1(a,6.);
  if(uKind==7)return .49+.012*hash1(a,1.4)+.012*hash1(a,8.)+.007*hash1(a,19.);
  if(uKind==8)return .515+.014*hash1(a,1.5)+.013*hash1(a,9.)+.008*hash1(a,22.);
  if(uKind==9)return .56+.03*hash1(a,2.2)+.012*hash1(a,6.);
  if(uKind==10)return .545+.022*hash1(a,1.5)+.004*hash1(a,8.);
  if(uKind==11)return .62+.016*hash1(a,1.2)+.05*exp(-pow(off(a,-.35)/.36,2.))+.03*exp(-pow(off(a,2.2)/.4,2.));
  return 9.;
}
// a run: down from the glaze at [w], [b] wide each way, its tip [l] under the rim; it melts into the glaze where it leaves it
float runs(float d,float a,float v,float w,float b,float l){float x=off(a,w+.03*sin(v*7.+w*9.));float r=b*(1.-.16*exp(-pow((v-l+b*3.)/(b*1.6),2.)));float c=r-length(vec2(x,max(0.,v-l+b))),h=clamp(.5+.5*(c-d)/.09,0.,1.);return mix(d,c,h)+.09*h*(1.-h);}
// from the glaze's edge, along the wall: plus on the glaze
float shore(float a,float u){float e=edge(a),s=(edge(a+.004)-e)/.004*uTall,d=(e-u)*uTall/sqrt(1.+s*s),v=u*uTall,T=uTall;
  if(uKind==8){d=runs(d,a,v,.66,.055,.585*T);d=runs(d,a,v,-.6,.04,.56*T);d=runs(d,a,v,2.6,.06,.6*T);}
  if(uKind==9){d=runs(d,a,v,-.08,.125,.8*T);d=runs(d,a,v,-.6,.15,.685*T);d=runs(d,a,v,.42,.15,.66*T);d=runs(d,a,v,1.03,.085,.7*T);d=runs(d,a,v,2.1,.12,.76*T);d=runs(d,a,v,3.3,.15,.69*T);d=runs(d,a,v,4.4,.1,.74*T);}
  if(uKind==10){d=runs(d,a,v,-.3,.17,.68*T);d=runs(d,a,v,2.4,.19,.67*T);}
  return d;}
float line(float d,float c,float w){w=max(w,uPx*.7);return exp(-pow((d-c)/w,2.));}
float past(float d){return ss(-uPx*.75,uPx*.75,d);}
float lip(float d){return d<0.?0.:.02*ss(0.,.03,d)*(1.-.6*ss(.04,.2,d));}

// what stands out of the wall, in halves of the rim
float relief(float a,float u){float v=u*uTall,h=.0035*N(a,v,1.7,1.3);
  if(uKind==0)h+=.0035*grain(a,v,34.);
  if(uKind==1)h+=.014*sin(u*58.)*ss(.13,.2,u)*(1.-ss(.66,.8,u));
  if(uKind==2)h+=.35*lip(shore(a,u));
  if(uKind==3)h+=.018*pow(.5+.5*cos(a*24.),.55)*ss(.05,.09,u)*(1.-ss(.92,.95,u));
  if(uKind==4)h+=.0025*grain(a,v,40.)*(1.-ss(.51,.53,u))-.01*exp(-pow((u-.522)/.01,2.));
  if(uKind==5)h+=.02*sin(u*27.+1.)*ss(.05,.15,u)*(1.-ss(.62,.72,u))+.3*lip(shore(a,u));
  if(uKind==6)h+=.7*lip(shore(a,u));
  if(uKind==7)h+=.5*lip(shore(a,u));
  if(uKind==8)h+=.7*lip(shore(a,u));
  if(uKind==9)h+=1.15*lip(shore(a,u));
  if(uKind==10)h+=.7*lip(shore(a,u));
  if(uKind==11)h+=.6*lip(shore(a,u));
  return h;}

// the colour of a place, and in w how wet it is: 0 bare clay, 1 glaze
vec4 clay(float a,float u){
  float v=u*uTall;vec3 g,b;float d,k,t;
  if(uKind==0){g=mix(hex(0xa87440),hex(0xc99560),.45+.6*cloud(a,v,2.4));g*=1.+.13*grain(a,v,38.);g=mix(g,hex(0xf0dcb4),specks(a,v,170.,.3,.3,3)*.6);g=mix(g,hex(0x5b3826),specks(a,v,110.,.22,.3,9)*.6);return vec4(mix(g,hex(0x5b3826),.5*(1.-ss(0.,.05,u))),.06);}
  if(uKind==1){g=mix(hex(0xece2c6),hex(0xd9c6a2),.25+.35*cloud(a,v,3.));g=mix(g,hex(0x5b3826),specks(a,v,86.,.17,.4,4)*.8);k=max(1.-ss(.02,.04,u+.006*N(a,1.,7.,1.)),ss(.94,.95,u));return vec4(mix(g,hex(0x5b3826)*(1.+.15*grain(a,v,30.)),k*.92),.8);}
  if(uKind==2){d=shore(a,u);g=mix(hex(0xe4ded4),hex(0xd2bfa4),.15+.3*cloud(a,v,3.));g=mix(g,hex(0x5b3826),max(max(specks(a,v,70.,.22,.6,2),specks(a,v,150.,.24,.5,8)*.85),specks(a,v,38.,.13,.5,5)));b=hex(0xc9aa86)*(1.+.07*grain(a,v,32.));b=mix(b,hex(0x5b3826),specks(a,v,120.,.18,.25,12)*.4);k=past(d);g=mix(b,g,k);g=mix(g,hex(0xb5906a),.55*line(d,.006,.008));return vec4(mix(g,hex(0x5b3826),.55*(1.-ss(.01,.03,u))),mix(.08,.8,k));}
  if(uKind==3){float f=.5+.5*cos(a*24.),on=ss(.05,.09,u)*(1.-ss(.92,.95,u));g=mix(hex(0xebe4d6),hex(0xd4bd9d),.15+.3*cloud(a,v,3.));g*=1.-.2*on*(1.-ss(0.,.45,f));g=mix(g,hex(0xc6a783),.4*on*ss(.88,1.,f));g=mix(g,hex(0x5b3826),specks(a,v,78.,.16,.3,6)*.75);return vec4(mix(g,hex(0x5b3826),.6*(1.-ss(.012,.035,u))),.5);}
  if(uKind==4){g=hex(0x86817b)*(1.+.2*grain(a,v,40.));g=mix(g,hex(0x1c1512),specks(a,v,190.,.33,.5,3)*.6);g=mix(g,hex(0xe2dcd2),specks(a,v,215.,.3,.3,12)*.55);b=mix(hex(0x80594e),hex(0x9c6a5e),.3+.3*cloud(a,v,2.6))*(1.+.07*grain(a,v,34.));k=ss(.52,.526,u+.003*N(a,1.,9.,1.));return vec4(mix(g,b,k),.08+.1*k);}
  if(uKind==5){d=shore(a,u);g=mix(hex(0xcfb183),hex(0xc08a52),.3+.45*(N(a,v,1.4,7.)*.7+N(a,v,3.,18.)*.4));g=mix(g,hex(0x5b3826),specks(a,v,95.,.15,.35,7)*.7);g=mix(g,hex(0x2c2a29),.75*(1.-ss(.01,.03,u)));b=hex(0x2c2a29)*(1.+.2*grain(a,v,36.));k=past(d);return vec4(mix(g,hex(0x7d6a50),line(d,.008,.012)*.5)*k+b*(1.-k),mix(.1,.85,k));}

  // the six that ran
  d=shore(a,u);k=past(d);float hair=fib(a,v,52.,5.),fine=fleck(a,v,34.,2.2),run=rills(a,v,15.),low=cloud(a,v,1.6);
  if(uKind==6){float net=fib(a,v,46.,1.9);t=u+.03*run;g=mix(hex(0xb56b45),hex(0xb9688a),ss(.0,.06,t));g=mix(g,hex(0xb483b4),ss(.06,.24,t));g=mix(g,hex(0x8f3f86),.5*weave(rills(a,v,20.),-.35,.25)*(1.-ss(.08,.24,u)));
    vec3 blue=mix(hex(0x7196de),hex(0xafc4ec),weave(fib(a+1.,v,60.,2.4),-.02,.45));blue=mix(blue,hex(0x5b7fda),.35*ss(.4,.6,u));g=mix(g,blue,weave(net,mix(-.85,.6,ss(.03,.46,u+.06*run)),.3)*.92);
    g=mix(g,hex(0xa27fc4),.5*weave(net,-.55,.2)*ss(.3,.5,u));g=mix(g,hex(0x9c7fc8),.55*line(d,.03,.025));g=mix(g,hex(0x8d3f86),.95*line(d,.003,.007));b=hex(0xf4f2f0)*(1.+.02*grain(a,v,42.));b=mix(b,hex(0xd9c0dc),.45*line(d,-.01,.012));}
  else if(uKind==7){float rim2=u+.05*run+.03*hair,dip=u-.15-.05*max(0.,run+.2)-.02*hair;g=mix(hex(0xbf7a5c),hex(0xcf82ae),ss(.0,.04,rim2));g=mix(g,hex(0xd88fae),ss(.2,.42,rim2));g=mix(g,hex(0xdd9c96),.6*ss(.36,.49,rim2));
    g=mix(g,hex(0x9a4fb0),.6*weave(rills(a,v,20.),-.12,.3)*(1.-ss(.03,.12,u))*ss(.012,.03,u));g=mix(g,hex(0xa24fa0),.8*ss(-.012,.004,u-.145)*(1.-ss(.0,.045,dip))*weave(hair+run,.25,.4));
    g=mix(g,hex(0xf3d3e2),.5*weave(hair,-.32,.3)*ss(.12,.26,u));g=mix(g,hex(0xb0609c),.35*weave(-hair,-.38,.25)*ss(.1,.2,u));g=mix(g,hex(0xf2c3cd),.45*line(d,.03,.022));g=mix(g,hex(0xb8487e),.85*line(d,.002,.007));
    b=mix(hex(0xe6d0da),hex(0xdabdcf),ss(.5,1.,u)+.2*low);b=mix(b,hex(0xf6ebf0),.3*weave(fib(a,v,40.,9.),-.35,.3));b=mix(b,hex(0xf4e4ea),.5*line(d,-.04,.05));return vec4(mix(b,g,k),.9);}
  else if(uKind==8){float dip=u-.145-.1*max(0.,run+.1)-.02*hair;t=u+.04*run+.02*hair;g=mix(hex(0xd9bb94),hex(0xbcdcc8),ss(.0,.035,t));g=mix(g,hex(0xb0dccf),ss(.05,.1,t));g=mix(g,hex(0x8ed3d8),ss(.13,.17,t));g=mix(g,hex(0xb6dae6),ss(.24,.4,t));
    g=mix(g,hex(0x3fb4bd),.85*ss(-.012,.004,u-.14)*(1.-ss(.0,.11,dip))*weave(hair+run,.2,.5));g=mix(g,hex(0xe3cf95),.6*weave(rills(a+2.,v,10.),-.42,.2)*ss(.17,.24,u)*(1.-ss(.36,.46,u)));
    g=mix(g,hex(0xeef8f8),.6*weave(hair,-.28,.3)*ss(.17,.3,u));g=mix(g,hex(0x5cb9cb),.4*weave(-hair,-.36,.25)*ss(.15,.25,u)*(1.-ss(.36,.44,u)));
    g=mix(g,mix(hex(0x5cc9ab),hex(0xa6ead3),weave(hair,0.,.4)),.9*(1.-ss(.02,.1,d+.05*run)));g=mix(g,hex(0xf2fbf8),.9*line(d,.002,.007));b=mix(hex(0xb8e2ee),hex(0x9bd0e2),.35*ss(.5,1.,u)+.25*low);b=mix(b,hex(0xe2f3f6),.25*weave(fib(a,v,40.,9.),-.35,.3));return vec4(mix(b,g,k),.92);}
  else if(uKind==9){float net=fib(a,v,44.,4.2),pat=cloud(a,v*.6,2.3);t=u+.05*run+.03*hair;g=mix(hex(0xc06836),hex(0xc97a74),ss(.0,.045,t));g=mix(g,hex(0xc4869f),ss(.05,.15,t));g=mix(g,hex(0xb295bc),ss(.15,.34,t));
    vec3 blue=mix(hex(0x6c98e4),hex(0xa9c6f0),weave(fib(a+1.,v,56.,3.),0.,.35));g=mix(g,blue,.95*weave(net,mix(-.85,.1,ss(.04,.4,u))+.7*pat+.35*run,.28));
    g=mix(g,hex(0xb98274),.8*weave(rills(a+1.,v,17.),-.42,.2)*ss(.16,.32,u));g=mix(g,hex(0x8a5fb4),.4*weave(-net,-.42,.2)*ss(.2,.36,u));
    g=mix(g,hex(0x84406e),.85*weave(fib(a+3.,v,34.,5.),mix(-.95,.0,ss(.3,.06,d)*ss(.02,.05,d)),.2));g=mix(g,hex(0x8fb0ee),.7*line(d,.026,.014));g=mix(g,hex(0xa65368),.9*line(d,.004,.009));b=hex(0xf5f3f0)*(1.+.014*grain(a,v,42.));b=mix(b,hex(0xe2c6cf),.4*line(d,-.012,.012));}
  else if(uKind==10){g=mix(hex(0xc4e6d0),hex(0xb2dcc0),.4+.5*low);g=mix(g,hex(0xdff2e2),.3*weave(hair,-.3,.35));g=mix(g,hex(0x9fd2b4),.25*weave(-hair,-.35,.3));g=mix(g,hex(0xd9eedb),.5*(1.-ss(.02,.12,u)));g=mix(g,hex(0xf4ecc4),.92*(1.-ss(.0,.13,d+.02*run)));g=mix(g,hex(0xfdfaf0),.8*line(d,.004,.012));
    b=hex(0xdf8b95)*(1.+.055*grain(a,v,44.));b=mix(b,hex(0xf0b4b8),.5*specks(a,v,230.,.36,.45,5));b=mix(hex(0xfbeeea),b,ss(.0,.075,-d+.03*grain(a,v,30.)));}
  else{t=u+.03*run;g=mix(hex(0x6ea584),hex(0x8dbd9c),ss(.0,.2,t));g=mix(g,hex(0xa6cdaf),.35+.4*low);g=mix(g,hex(0x639c7b),.4*weave(hair,-.25,.35));g=mix(g,hex(0xcbe4cc),.3*weave(-hair,-.3,.3));g=mix(g,hex(0xd9c57e),.62*(1.-ss(.0,.13,d+.03*low))*(.7+.3*run));
    g=mix(g,hex(0xe6bd66),.8*line(d,.006,.014));b=hex(0xf3f0ec)*(1.+.02*grain(a,v,42.));b=mix(b,hex(0xf3e2b8),.7*line(d,-.012,.016));}
  return vec4(mix(b,g,k),mix(.1,1.,k));
}
vec3 inner(float a,float v){
  float fine=fib(a,v,44.,3.),run=rills(a,v,13.);vec3 g;
  if(uKind==6)return mix(mix(hex(0x9c4a86),hex(0x8e86cc),weave(fine,-.05,.35)),hex(0xb55a78),ss(.25,.7,v));
  if(uKind==7)return mix(mix(hex(0xc964a8),hex(0x9b3590),ss(.05,.5,v+.12*run)),hex(0xe6a3cb),.5*ss(.1,.6,-fine));
  if(uKind==8)return mix(mix(hex(0xb8e0cf),hex(0x4bb6bc),ss(.05,.5,v+.16*run)),hex(0xdff3ea),.45*ss(.1,.6,-fine));
  if(uKind==9)return mix(mix(hex(0xb0587a),hex(0x7c3f80),ss(.05,.45,v+.12*run)),hex(0x8a8fcc),.55*ss(.1,.55,fine));
  if(uKind==10)return mix(hex(0xaadfc0),hex(0x86cba4),ss(.0,.6,v))*(1.+.02*fine);
  if(uKind==11)return mix(hex(0x86bb95),hex(0x5b9a76),ss(.0,.6,v+.06*run))*(1.+.05*fine);
  int c=uKind==0?0x8a5c30:uKind==1?0xe0d6ba:uKind==2?0xcac2b5:uKind==3?0xd2c9b8:uKind==4?0x6d6862:0xb09266;return hex(c)*(1.+.05*grain(a,v,26.));
}

float pack(float d){return .5+.5*sign(d)*sqrt(min(1.,abs(d)/3.));}
void main(){vec2 f=gl_FragCoord.xy/uSize;float a=(f.x*2.-1.)*PI;
  if(f.y>uSplit){o0=vec4(clamp(inner(a,(f.y-uSplit)/(1.-uSplit)*INNER),0.,1.),1);o1=vec4(.5,.5,0,1);return;}
  float u=f.y/uSplit,e=uPx,h=relief(a,u);
  o0=clamp(clay(a,u),0.,1.);o1=vec4(pack((relief(a+e,u)-h)/e),pack((relief(a,u+e/uTall)-h)/e),0,1);}`.replace(/INNER/g, '1.2');

/** Bends the skin around the cup and puts the room's light on it. */
export const DRAW = `#version 300 es
precision highp float; precision highp int; precision highp sampler2D;
uniform sampler2D uOut,uSkin,uLean;  // uOut: half the width at each height, in halves of the rim
uniform int uKind, uPart, uMany;     // part: 0 wall, 1 inside, 2 rim, 3 handle
uniform float uWin,uTall, uBend, uDeep, uWall, uPx, uSpin, uHigh, uSplit; // lengths in halves of the rim; uPx is one dot
uniform vec2 uZero, uH[4], uSize; uniform float uThick;
out vec4 o;
const float PI=3.14159265;
#define ss smoothstep
vec3 hex(int c){return vec3(float((c>>16)&255),float((c>>8)&255),float(c&255))/255.;}
vec4 skin(sampler2D s,float a,float y){float l=max(0.,log2(uPx/float(uMany)*uSize.x/(2.*PI)));return textureLod(s,vec2(a/(2.*PI)+.5,y),l);}
vec4 clay(float a,float u){return skin(uSkin,a,clamp(u,.004,.994)*uSplit);}
vec3 inner(float a,float v){return skin(uSkin,a,uSplit+(1.-uSplit)*clamp(v/INNER,.02,.98)).rgb;}
vec2 dents(float a,float u){vec2 d=skin(uLean,a,clamp(u,.004,.994)*uSplit).rg*2.-1.;return sign(d)*d*d*3.;}
vec3 ring(float a){
  int c=uKind==0?0xc18c56:uKind==1?0x7a4c32:uKind==2?0x9a7858:uKind==3?0xa98360:uKind==4?0x8d8882:uKind==5?0x7c6548:uKind==6?0xc07c56:uKind==7?0xd9987c:uKind==8?0xdcc4a4:uKind==9?0xc96f3e:uKind==10?0xe2efd6:0x9dcbaa;return hex(c);
}

// the room: a big soft window at the left, a thin one at the right, pale walls
vec3 room(vec3 r,float gl){
  float az=atan(r.x,r.z),el=asin(clamp(r.y,-1.,1.)),e=mix(.5,.018,ss(.2,.9,gl));
  float w=ss(-1.5-e,-1.5+e,az)*(1.-ss(-.92-e,-.92+e,az))*ss(-.62-e,-.62+e,el)*(1.-ss(.78-e,.78+e,el));w*=.5+.5*ss(-.6,.7,el);
  float s=ss(1.42-e,1.42+e,az)*(1.-ss(1.6-e,1.62+e,az))*ss(-.5-e,-.5+e,el)*(1.-ss(.9-e,.9+e,el));
  return vec3(1.,.99,.97)*(w*uWin+s*uWin*.3+mix(.35,1.1,ss(-.5,.9,el)));
}
vec3 light(vec3 c,float gl,vec3 n,vec3 eye,float shade){
  float k=dot(n,normalize(vec3(-.6,.55,.62)))*.5+.5,q=max(0.,dot(n,normalize(vec3(.9,.1,.15))));
  vec3 d=mix(vec3(.4,.385,.41),vec3(1.05,1.035,1.01),ss(.12,.98,k))+.09*q*q;d*=mix(.86,1.,ss(-.9,.2,n.y));
  float nv=clamp(dot(n,eye),0.,1.),f=.035+.6*pow(1.-nv,5.);
  vec3 r=reflect(-eye,n);
  c=mix(c*c*1.06,c,ss(.05,.75,k*shade)); // its own colour deepens in the shade, instead of going grey
  return c*mix(vec3(1.12),vec3(1),ss(.05,.75,k*shade))*d*shade+room(r,gl)*f*gl*mix(1.,shade,.6);
}
float width(float u){float x=clamp(u,0.,1.)*127.;int i=int(x);return mix(texelFetch(uOut,ivec2(i,0),0).r,texelFetch(uOut,ivec2(min(127,i+1),0),0).r,fract(x));}

vec4 dot1(vec2 p){ // p from the middle of the rim, y down
  float tilt=asin(clamp(uDeep,0.,.5));vec3 eye=vec3(0,sin(tilt),cos(tilt));
  if(uPart==0){
    float u=clamp((p.y-uDeep*.8)/uTall,0.,1.),s=0.;
    for(int i=0;i<9;i++){s=clamp(p.x/width(u),-1.,1.);u=mix(u,clamp((p.y-mix(uDeep,uBend,u)*sqrt(1.-s*s))/uTall,0.,1.),.8);}
    s=clamp(p.x/width(u),-.9995,.9995);float a=asin(s),t=a+uSpin;vec2 bumps=dents(t,u);
    float dr=(width(u+.008)-width(u-.008))/(min(1.,u+.008)-max(0.,u-.008))/uTall,dv=dr+bumps.y,da=bumps.x;
    vec3 n=normalize(vec3(sin(a),0,cos(a))+vec3(0,clamp(dv,-2.2,2.2),0)-vec3(cos(a),0,-sin(a))*da);
    float hollow=max(0.,(width(u-.05)+width(u+.05))*.5-width(u))*step(.05,u)*step(u,.95);
    vec4 c=clay(t,u);float sh=(1.-min(.45,hollow*5.))*mix(1.,.8,ss(.84,1.,u))*mix(.86,1.,ss(0.,.03,u));
    return vec4(light(c.rgb,c.a,n,eye,sh),1);
  }
  if(uPart==1){
    float s=clamp(p.x,-.999,.999),c=sqrt(1.-s*s),v=max(0.,p.y+uDeep*c),a=PI-asin(s);vec3 n=normalize(vec3(-s,.12,c));
    return vec4(light(inner(a+uSpin,v),clay(0.,.1).a*.8,n,eye,mix(1.,.62,ss(0.,.34,v))),1);
  }
  if(uPart==2){
    float so=length(p/vec2(1.012,uDeep*1.03)),si=length(p/vec2(1.-uWall,uDeep*(1.-uWall*1.7))),t=clamp((si-1.)/max(1e-4,si-1.+1.-so),0.,1.)*2.-1.,a=atan(p.x,p.y/uDeep);
    vec3 n=normalize(vec3(sin(a)*t,sqrt(max(0.,1.-t*t))+.12,cos(a)*t));float g=clay(0.,.1).a;
    return vec4(light(ring(a+uSpin),g*.8,n,eye,1.),1);
  }
  float best=9.,at=0.;vec2 q=uH[0],near=q;
  for(int i=1;i<=40;i++){float t=float(i)/40.,m=1.-t;vec2 b=m*m*m*uH[0]+3.*m*m*t*uH[1]+3.*m*t*t*uH[2]+t*t*t*uH[3],ab=b-q,c=q+ab*clamp(dot(p-q,ab)/dot(ab,ab),0.,1.);float d=length(p-c);if(d<best){best=d;at=t;near=c;}q=b;}
  float hw=uThick*mix(1.12,.94,ss(0.,.25,at)*(1.-ss(.8,1.,at))),t=best/hw;if(t>1.+uPx/hw)return vec4(0);
  vec2 out2=(p-near)/max(best,1e-5);float z=sqrt(max(0.,1.-t*t));vec3 n=normalize(vec3(out2.x*t,-out2.y*t,z));
  float u=clamp(p.y/uHigh,.02,1.);vec4 c=clay(1.2+t*.35*sign(out2.x)+at*.8,u);
  float sh=mix(.62,1.,ss(0.,.16,at))*mix(1.,.7,ss(.86,1.,at))*mix(1.,.86,ss(.2,1.,out2.x<0.?t:0.));
  return vec4(light(c.rgb,c.a,n,eye,sh),1)*clamp((1.-t)*hw/uPx+.5,0.,1.);
}
void main(){vec4 c=vec4(0);vec2 f=vec2(gl_FragCoord.x,uZero.y-gl_FragCoord.y);
  for(int i=0;i<uMany;i++)for(int j=0;j<uMany;j++)c+=clamp(dot1((f-.5+(vec2(i,j)+.5)/float(uMany)-vec2(uZero.x,0))*uPx),0.,1.);
  o=c/float(uMany*uMany);}`.replace(/INNER/g, '1.2');
