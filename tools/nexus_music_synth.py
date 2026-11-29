"""Nexus2 library music: original dark ambient loop (no samples). Slow minor pads, sub bass,
muffled tone, long reverb, faint rain/tape hiss. Seamless loop."""
import numpy as np, wave, sys
SR=44100; rng=np.random.default_rng(3)
BAR=9.0  # seconds per chord
# F minor-ish progression (low register): Fm - Db - Eb - Cm, twice with a variation
def m(n): return 440*2**((n-69)/12)
prog=[[41,48,53,56,60],[37,44,49,53,56],[39,46,51,55,58],[36,43,48,51,55],
      [41,48,53,56,63],[37,44,49,53,60],[39,46,51,55,62],[36,43,48,51,58]]
L=int(SR*BAR*len(prog)); t=np.arange(L)/SR
out=np.zeros(L)
def lp(x,fc):
    X=np.fft.rfft(x); f=np.fft.rfftfreq(len(x),1/SR); X*=1/(1+(f/fc)**4); return np.fft.irfft(X,len(x))
for i,ch in enumerate(prog):
    s=int(i*BAR*SR); n=int((BAR+4)*SR); tt=np.arange(n)/SR
    env=np.clip(tt/2.5,0,1)*np.clip((BAR+4-tt)/4,0,1)
    seg=np.zeros(n)
    for k,note in enumerate(ch):
        f=m(note); amp=0.5 if k==0 else 0.22
        for det in (-0.12,0.0,0.13):  # slow detuned voices (warm chorus)
            wob=1+0.0015*np.sin(2*np.pi*0.11*tt+k+det*10)
            ph=2*np.pi*np.cumsum(f*(1+det/100)*wob)/SR
            seg+=amp*(np.sin(ph)+0.25*np.sin(2*ph)+0.08*np.sin(3*ph))
    sub=0.6*np.sin(2*np.pi*m(ch[0]-12)*tt)*np.clip(tt/1.5,0,1)
    seg=(seg+sub)*env
    idx=np.arange(s,s+n)%L; np.add.at(out,idx,seg)   # wraps → seamless loop
# soft melody bell, sparse, low-passed (one note per chord, pentatonic from chord tones)
for i,ch in enumerate(prog):
    for j,off in enumerate((2.0,5.5)):
        if (i+j)%3==2: continue
        f=m(ch[(i+j)%len(ch)]+12); n=int(SR*5); tt=np.arange(n)/SR
        b=(np.sin(2*np.pi*f*tt)+0.3*np.sin(2*np.pi*f*2.01*tt))*np.exp(-tt/1.4)*np.clip(tt/0.02,0,1)*0.18
        s=int((i*BAR+off)*SR); idx=np.arange(s,s+n)%L; np.add.at(out,idx,b)
out=lp(out,700)
# rain / tape hiss: pink-ish noise, muffled, gently breathing
noise=rng.standard_normal(L); noise=lp(noise,1800); noise-=lp(noise,200)
noise*=0.05*(1+0.3*np.sin(2*np.pi*t/23))
out+=noise
# reverb: FFT convolution with decaying noise IR (circular → loop-safe)
ir_n=int(SR*4.5); ir=rng.standard_normal(ir_n)*np.exp(-np.arange(ir_n)/SR/1.3); ir=lp(np.pad(ir,(0,0)),1500)
IR=np.zeros(L); IR[:ir_n]=ir
wet=np.fft.irfft(np.fft.rfft(out)*np.fft.rfft(IR),L); wet/=np.abs(wet).max()+1e-9
dry=out/np.abs(out).max()
mono=0.55*dry+0.45*wet
# stereo: small decorrelated delay
d=int(SR*0.013); left=mono; right=np.roll(mono,d)*0.97+0.03*np.roll(wet,int(SR*0.031))
st=np.stack([left,right],1); st/=np.abs(st).max(); st*=10**(-3/20)
w=wave.open(sys.argv[1],'wb'); w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR)
w.writeframes((st*32767).astype('<i2').tobytes()); w.close(); print('ok', L/SR)
