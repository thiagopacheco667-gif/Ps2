#!/usr/bin/env python3
"""Nexus2 (22/12): the sounds the owner chose in the editor "Nexus 2: som, barra e disco", synthesised here, nothing
downloaded: "Mergulho" (entering a game: it swells from the tap and hits as the lid latches), "Mini mergulho" (the bar, one
file per flight, landing with the bubble) and the disc leaving and seating. Writes wavs to the folder given and, with
ffmpeg, res/raw/nx_*.ogg. Needs numpy.   python3 entrada_e_barra.py /tmp/saida"""
import os, subprocess, sys, wave
import numpy as np
OUT=sys.argv[1] if len(sys.argv)>1 else '/tmp/nexus_sons'
RAW=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..','platforms','android','app','src','main','res','raw')
LK=.43  # the lid latches 430 ms after the tap
SR=48000; rng=np.random.default_rng(22)
def T(d): return np.arange(int(SR*d))/SR
def buf(d): return np.zeros((int(SR*d),2))
def add(b,x,t=0,g=1,pan=0):
    i=int(t*SR); n=min(len(x),len(b)-i)
    if n<=0: return
    if x.ndim==1:
        a=(pan+1)*np.pi/4; x=np.stack([x*np.cos(a)*1.414,x*np.sin(a)*1.414],1)
    b[i:i+n]+=g*x[:n]
def band(x,lo,hi,s=.35):
    n=len(x); F=np.fft.rfft(x,axis=0); f=np.fft.rfftfreq(n,1/SR)+1e-6; l=np.log2(f)
    m=1/(1+np.exp(-(l-np.log2(lo))/s*4))*1/(1+np.exp((l-np.log2(hi))/s*4))
    return np.fft.irfft((F.T*m).T,n,axis=0)
def noise(d,lo,hi,s=.35):
    x=band(rng.standard_normal(int(SR*d)+4096),lo,hi,s)[2048:2048+int(SR*d)]; return x/(np.abs(x).max()+1e-9)
def att(n,a): e=np.ones(n); k=max(1,int(a*SR)); k=min(k,n); e[:k]=.5-.5*np.cos(np.pi*np.arange(k)/k); return e
def fin(x,r=.01):
    k=int(r*SR); x=x.copy(); w=.5+.5*np.cos(np.pi*np.arange(k)/k); x[-k:]=(x[-k:].T*w).T; return x
def modal(parts,d,a=.0008):
    t=T(d); y=np.zeros_like(t)
    for f,g,tau in parts: y+=g*np.sin(2*np.pi*f*t+rng.uniform(0,.6))*np.exp(-t/tau)
    return y*att(len(t),a)
def glass(f,tau,bright=1.,a=.0015):
    p=[(f*.9994,.55,tau),(f*1.0006,.55,tau*.92),(f*2.32,.20*bright,tau*.42),(f*4.25,.09*bright,tau*.2),(f*6.63,.035*bright,tau*.1)]
    return modal([q for q in p if q[0]<15000],min(tau*7,3.2),a)
def plastic(body,b=1.,tau=.012,L=.24):
    d=.16; y=.5*modal([(body*2.3,.5,tau*1.6),(body*4.1,.45,tau*1.2),(body*7.7,.35,tau*.8),(body*12.9,.22,tau*.5)],d,.0004)
    n=noise(d,900,5200)*np.exp(-T(d)/.0032); t=T(d)
    lo=np.sin(2*np.pi*(body*t+body*.35*.02*(1-np.exp(-t/.02))))*np.exp(-t/.026)*att(len(t),.0015)
    return y+.45*b*n+L*lo
_ir={}
def ir(d,damp,seed):
    r=np.random.default_rng(seed); n=int(SR*d); t=np.arange(n)/SR; out=np.zeros((n,2))
    for lo,hi,rt in [(120,500,d*.9),(500,1600,d*.8),(1600,4500,d*.55),(4500,12000,d*.3*damp)]:
        x=r.standard_normal((n,2)); out+=band(x,lo,hi,.5)*np.exp(-6.9*t/rt)[:,None]
    k=int(.008*SR); out[:k]*=np.linspace(0,1,k)[:,None]; return out/np.sqrt((out**2).sum(0).mean())
def verb(b,d=.7,wet=.16,damp=1.):
    k=(d,damp)
    if k not in _ir: _ir[k]=ir(d,damp,int(d*1000))
    h=_ir[k]; n=len(b)+len(h); N=1<<int(np.ceil(np.log2(n)))
    w=np.stack([np.fft.irfft(np.fft.rfft(b[:,c],N)*np.fft.rfft(h[:,c],N),N)[:len(b)] for c in (0,1)],1)
    return b+wet*w
def sweeplp(x,f0,f1,tau):
    fs=np.geomspace(f0,f1,9); t=np.arange(len(x))/SR; pos=(1-np.exp(-t/tau))*8; y=np.zeros_like(x)
    for i,f in enumerate(fs):
        w=np.clip(1-np.abs(pos-i),0,1); y+=(band(x,20,f,.6).T*w).T
    return y
def loud(b):  # loudest 60 ms, heard through a phone speaker (nothing under 400 Hz)
    x=band(b,400,9000,.5).mean(1); w=int(.06*SR); e=np.convolve(x**2,np.ones(w)/w,'valid') if len(x)>w else np.array([(x**2).mean()])
    return 10*np.log10(e.max()+1e-12)
def save(name,b,db):
    b=fin(b,.03); b=b*10**((db-loud(b))/20); pk=np.abs(b).max()
    if pk>.89: b=np.tanh(b/.89*.98)*.89 if pk<1.4 else b*.89/pk
    e=np.nonzero(np.abs(b).max(1)>2e-4)[0]; b=b[:min(len(b),e[-1]+int(.04*SR))]; b=fin(b,.02)
    w=wave.open(os.path.join(OUT,name+'.wav'),'wb'); w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR)
    w.writeframes((np.clip(b,-1,1)*32767).astype('<i2').tobytes()); w.close()
    print(f'{name:14s} {len(b)/SR:5.2f}s pico {20*np.log10(np.abs(b).max()):6.1f} dB  nivel {loud(b):6.1f} dB')
NOTE=[880.0,1108.73,1318.51,1479.98]; PAN=[-.45,-.15,.15,.45]
def pad(fs,d,a,tau,seed=1):
    r=np.random.default_rng(seed); t=T(d); y=np.zeros((len(t),2))
    for f,g in fs:
        for c in (0,1):
            for dt in (-.0016,.0013,.0004):
                ph=r.uniform(0,6.28); x=sum((1/k**1.7)*np.sin(2*np.pi*f*(1+dt*(1 if c else -1))*k*t+ph*k) for k in range(1,7) if f*k<12000); y[:,c]+=g*x/3
    return y*(att(len(t),a)*np.exp(-np.maximum(0,t-a)/tau))[:,None]
def entrar():
    b=buf(4.0)
    n=int(LK*SR); up=(np.arange(n)/n)**2.6
    air=np.stack([noise(LK,500,3800),noise(LK,500,3800)],1)*up[:,None]; add(b,air,0,.055)
    rv=glass(587.33,.35)[:n][::-1]+.6*glass(880,.3)[:n][::-1]; add(b,rv*np.linspace(.2,1,n),0,.16)
    p=pad([(73.42,1.0),(110,.7),(146.83,.75),(220,.55),(329.63,.34),(369.99,.26),(440,.16)],3.4,.035,.85); add(b,sweeplp(p,5200,260,.55),LK,.42)
    t=T(1.2); s=np.sin(2*np.pi*(49*t+34*.09*(1-np.exp(-t/.09))))*np.exp(-t/.28)*att(len(t),.004); add(b,s,LK,.62)
    for f,dt,pn,g in [(1174.7,.05,-.5,.10),(1760,.17,.5,.075),(1480,.31,-.2,.055),(2349.3,.46,.3,.035),(1318.5,.66,-.6,.03)]: add(b,glass(f,.28,.6),LK+dt,g,pn)
    save('entrar',verb(b,2.4,.20,.8),-21)
def disco():
    b=buf(.5); add(b,plastic(300,.7,.007),0,.6); add(b,noise(.22,1400,5200)*np.sin(np.pi*np.linspace(0,1,int(.22*SR)))**2,.01,.05); add(b,modal([(2960,.3,.05),(4430,.2,.035)],.3,.001),.012,.12); save('disco_solta',verb(b,.25,.07),-31)
    b=buf(.8); add(b,plastic(170,1,.013),0,.8); add(b,modal([(1240,.5,.06),(2085,.35,.045),(3310,.2,.03)],.5,.0008),.002,.16); add(b,plastic(230,.6,.008),.085,.3); save('disco_encaixa',verb(b,.3,.08),-26)
def pan2(x,p0,p1):
    n=len(x); p=np.linspace(p0,p1,n); a=(p+1)*np.pi/4; return np.stack([x*np.cos(a)*1.414,x*np.sin(a)*1.414],1)
land=lambda i,j:(620+60*abs(i-j))*.8/1000
def voo(i,j):
    L=land(i,j); b=buf(L+1.3); n=int(L*SR); air=noise(L,450,3000)*(np.arange(n)/n)**2.4
    add(b,pan2(fin(air,.008),PAN[i],PAN[j]),0,.055); t=T(.12); add(b,np.sin(2*np.pi*(150*t+30*.02*(1-np.exp(-t/.02))))*np.exp(-t/.022)*att(len(t),.003),0,.16,PAN[i])
    ch=[(220,329.63,440),(246.94,369.99,493.88),(277.18,440,554.37),(329.63,493.88,659.26)][j]
    p=pad([(ch[0],1),(ch[1],.7),(ch[2],.42)],1.0,.012,.17,7+j); add(b,fin(sweeplp(p,3400,300,.11),.15),L,.55)
    t=T(.4); add(b,np.sin(2*np.pi*(86*t+60*.035*(1-np.exp(-t/.035))))*np.exp(-t/.07)*att(len(t),.003),L,.20); return verb(b,.9,.13,.6),-29
if __name__=='__main__':
    os.makedirs(OUT,exist_ok=True); entrar(); disco(); names=['entrar','disco_solta','disco_encaixa']
    for i in range(4):
        for j in range(4):
            if i!=j: b,db=voo(i,j); save(f'nav_{i}{j}',b,db); names.append(f'nav_{i}{j}')
    for n in names: subprocess.run(['ffmpeg','-v','error','-y','-i',os.path.join(OUT,n+'.wav'),'-c:a','libvorbis','-q:a','5',os.path.join(RAW,f'nx_{n}.ogg')],check=True)
