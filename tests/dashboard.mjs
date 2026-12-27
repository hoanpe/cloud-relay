// Developer smoke test against a running receiver. Never persist pairing codes or LAN addresses.
import { chromium } from 'playwright-core';
import assert from 'node:assert/strict';
import { mkdir } from 'node:fs/promises';
const browser=await chromium.launch({channel:process.env.BROWSER_CHANNEL||'chrome',headless:true});
try{
 const page=await browser.newPage({viewport:{width:1280,height:900}});
 const errors=[];
 page.on('pageerror',e=>errors.push(e.message));
 page.on('console',m=>{if(m.type()==='error')errors.push(m.text())});
 await page.goto('http://127.0.0.1:58641/');
 await page.waitForFunction(()=>document.querySelector('#state').textContent!=='…');
 assert.equal(await page.locator('#url').textContent(),'http://127.0.0.1:58641/obs');
 await mkdir('out',{recursive:true});
 for(const lang of ['vi','en']){
   if(await page.locator('html').getAttribute('lang')!==lang)await page.locator('#lang').click();
   for(const [width,height] of [[1280,900],[390,844],[900,780]]) {
     await page.setViewportSize({width,height});
     const overflow=await page.evaluate(()=>document.documentElement.scrollWidth-innerWidth);
     assert.ok(overflow<=1,'Horizontal overflow '+lang+' '+width+' '+overflow);
     await page.screenshot({path:'out/panel-'+lang+'-'+width+'.png',fullPage:true,mask:['#pin','#ip','#check','#device','#peer'].map(s=>page.locator(s)),maskColor:'#8477b5'});
   }
 }
 assert.deepEqual(errors,[]);
 console.log('Dashboard passed: 2 languages, 3 sizes, OBS URL, no page errors.');
}finally{await browser.close();}
