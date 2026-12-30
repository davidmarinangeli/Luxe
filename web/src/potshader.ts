// The twelve pottery cups, dot by dot: which place of the wall a dot shows, what the clay or glaze is like there, and what the room does on it.
// The skin comes ready made, a picture of the whole wall laid flat (cupskins/, made from potbake.ts): here it is bent around the cup and lit.
// The phone's twin can run the same text in OpenGL ES 3.
export const VERT = `#version 300 es
void main(){vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);gl_Position=vec4(p*2.-1.,0,1);}`;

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
vec4 clay(float a,float u){float y=clamp(u,.004,.994)*uSplit;return vec4(skin(uSkin,a,y).rgb,skin(uLean,a,y).b);}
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
