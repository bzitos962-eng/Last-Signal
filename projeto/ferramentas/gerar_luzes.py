import numpy as np
from PIL import Image
D="../src/main/resources/assets/lastsignal/textures/entity/"
def sai(a,n): 
    a=np.clip(a,0,1); r=np.random.default_rng(3).uniform(-.5,.5,a.shape)/255
    Image.fromarray((np.clip(np.where(a>0.002,a+r,0),0,1)*255).round().astype("uint8")).convert("RGB").save(D+n)
# brilho em volta da lente: miolo pequeno, halo largo que some antes da borda
n=128; y,x=np.mgrid[0:n,0:n]; q=np.hypot(x-63.5,y-63.5)/63.5; some=np.clip(1-q,0,1)**1.6
sai(some*(.95*np.exp(-(q/.13)**2)+.42*np.exp(-q/.17)+.16*np.exp(-q/.42)),"luz_brilho.png")
# facho na neblina: abre e some, sem borda nem ponta
h,w=256,128; v,u=np.mgrid[0:h,0:w]; v=(v+.5)/h; u=((u+.5)/w-.5)*2; l=.05+.62*v
sai(np.exp(-(u/l)**2*1.9)*(1-v)**1.7*np.clip(v/.02,0,1)*(.30+.70*np.exp(-v*4))*np.clip((1-np.abs(u))/.25,0,1),"luz_facho.png")
# a luz no chao: duas manchas que se juntam e vao sumindo para longe
h,w=256,192; v,u=np.mgrid[0:h,0:w]; v=(v+.5)/h; u=((u+.5)/w-.5)*2; a=0
for s in (-1,1): a=a+np.exp(-((u-s*(.13+.05*v))/(.10+.36*v))**2)
a=a*np.clip(v/.16,0,1)**1.5*(3-2*np.clip(v/.16,0,1)**.5)*.62*(1-v)**1.5*np.exp(-v*.9); k=np.clip((1-np.abs(u))/.4,0,1); a*=k*k*(3-2*k)
sai(a/a.max(),"luz_chao.png")
