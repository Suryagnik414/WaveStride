const assert=require('assert').strict;
const Meter=require('../app/src/main/assets/meter.js');
const m=new Meter();
let now=0;
function step(db=-55, move=false, mhz=2412, n=1){now+=1000;return m.sample(db,mhz,n,move,now);}
function run(count,db){for(let i=0;i<count;i++)step(typeof db==='function'?db(i):db);}
function start(){
  step();assert(m.start());run(5);assert.equal(m.phase,'quiet');
}
assert(!m.start());
start();run(24,i=>-55+i%3-1);assert.equal(step(),'walk');
assert.equal(m.base,-55);assert.equal(m.limit,3);
run(14,i=>i%2?-60:-55);assert.equal(step(),'monitor');
assert(m.result.clear);assert.equal(m.result.high,7);
run(4,-59);assert.equal(m.events,1);
step();step(-49);assert.equal(m.events,2);
assert.equal(m.csv().trim().split('\n').length,47);
step(-50,true);assert(!m.active);assert(m.notice.includes('Phone moved'));
start();run(40);assert(m.result.flat && !m.result.clear);
step(-127);assert(!m.live && !m.active);assert.equal(m.trace.length,0);
start();run(25,i=>i%2?-64:-55);run(15,-40);assert(!m.result.clear);
step(-40,false,5200);assert(!m.active && m.live);
start();step(-55,false,2412,2);assert(!m.active);
start();now+=5000;step();assert(!m.active);
start();run(25);run(15);run(1800);assert(!m.active);assert.equal(m.data.length,1840);
assert(m.csv().length<500000);
step();m.start();run(4);step(-55,true);assert.equal(m.left,5);
console.log('Meter tests passed.');
