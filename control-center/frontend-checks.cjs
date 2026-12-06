const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
class Element{
 constructor(){this.children=[];this.value='';this.textContent='';this.checked=false;this.open=false;this.classList={toggle(){}};}
 append(e){this.children.push(e);}replaceChildren(){this.children=[];}showModal(){this.open=true;}close(){this.open=false;}
}
const elements=new Map(),document={getElementById(id){if(!elements.has(id))elements.set(id,new Element());return elements.get(id);},createElement(){return new Element();},querySelectorAll(){return [...elements.values()];}};
const initial={enabled:true,counts:{total:1},policy:{minimumVersion:'0.9.7',autoApprove:true},versions:['0.9.7','0.9.6'],devices:[{deviceId:'a'.repeat(64),nickname:'<img onerror=alert(1)>',status:'approved',model:'Phone',version:'0.9.6'}],audit:[]};
let server=structuredClone(initial),lastRequest;
const runtime=vm.createContext({document,console,Date,Set,Error,location:{reload(){}},initializeApp:x=>x,getAuth:()=>({currentUser:{getIdToken:async()=>'fixture'}}),setPersistence:async()=>{},inMemoryPersistence:{},setInterval(){},GoogleAuthProvider:class{},signInWithPopup:async()=>{},signOut:async()=>{},fetch:async(url,opts)=>{if(url==='/api/admin-config')return{ok:true,json:async()=>({})};lastRequest=JSON.parse(opts.body);if(lastRequest.action==='setPolicy')server.policy=lastRequest.payload;return{ok:true,json:async()=>({ok:true,state:structuredClone(server)})};}});
let source=fs.readFileSync('control-center/frontend/index.html','utf8').match(/<script type="module">([\s\S]*?)<\/script>/)[1].replace(/^import.*;$/gm,'');
source+='\nglobalThis.test={below,render,change,setState:s=>state=s};';
(async()=>{
 await new vm.Script('(async()=>{'+source+'})()').runInContext(runtime);
 runtime.test.setState(structuredClone(initial));runtime.test.render();
 assert.equal(elements.get('minimumVersion').value,'0.9.7');
 assert.equal(runtime.test.below('0.9.10','0.9.7'),false);assert.equal(runtime.test.below('0.9.7-test','0.9.7'),true);
 elements.get('minimumVersion').value='0.9.6';elements.get('minimumVersion').onchange();
 elements.get('automatic').checked=false;elements.get('manual').checked=true;elements.get('manual').onchange();
 await runtime.test.change('getState');assert.equal(elements.get('minimumVersion').value,'0.9.6','refresh preserves unsaved draft');assert.equal(elements.get('automatic').checked,false);
 elements.get('savePolicy').onclick();assert.equal(elements.get('confirm').open,true,'policy save requires confirmation');
 assert.equal(lastRequest.action,'getState','no policy write before confirmation');
 await runtime.test.change('setPolicy',{minimumVersion:'0.9.6',autoApprove:false});
 assert.equal(lastRequest.payload.autoApprove,false);assert.equal(elements.get('policyHint').textContent,'นโยบายปัจจุบัน');
 console.log('PASS: admin script syntax, policy rendering, version comparison, unsaved draft retention, save confirmation and manual approval payload');
})().catch(e=>{console.error(e);process.exitCode=1;});
