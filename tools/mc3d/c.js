const {chromium}=require('playwright');(async()=>{const b=await chromium.launch({args:['--allow-file-access-from-files','--use-gl=swiftshader','--enable-unsafe-swiftshader']});
const p=await b.newPage({viewport:{width:600,height:560}});const e=[];p.on('pageerror',x=>e.push(x.message));
for(const o of ['0','0.003','0.006','0.009','0.012']){await p.goto('file://'+__dirname+'/c.html?out='+o+'&el='+(process.argv[2]||32)+'&base='+(process.argv[3]||0.012));await p.waitForFunction(()=>window.done,null,{timeout:30000});
if(o==='0')console.log(JSON.stringify(await p.evaluate(()=>window.info)));await p.screenshot({path:'C_'+o+'.png',omitBackground:true});}
if(e.length)console.log(e);await b.close()})();
