'use strict';
function quantile(values,p){
  const sorted=values.slice().sort((a,b)=>a-b);
  return sorted[Math.max(0,Math.ceil(p*sorted.length)-1)];
}
class Meter {
  constructor(){
    this.phase='idle'; this.data=[]; this.trace=[]; this.live=false; this.notice='';
    this.base=null; this.limit=null; this.result=null; this.active=false;
    this.repeats=0; this.events=0; this.flag=false; this.left=0;
  }
  start(){
    if(!this.live || this.active)return false;
    this.active=true; this.phase='settle'; this.left=5; this.startTime=this.time;
    this.data=[]; this.base=null; this.limit=null; this.result=null; this.events=0;
    this.notice=''; this.flag=false; this.repeats=0;
    return true;
  }
  stop(reason){
    if(this.active){
      this.phase='done';this.active=false;this.left=0;this.notice=reason||'';this.flag=false;
    }
  }
  sample(db,mhz,network,moved,time){
    const valid=Number.isInteger(db) && db>-127 && db<0;
    const changed=this.live && (network!==this.network || this.mhz!==mhz);
    const gap=this.live && (time-this.time>3500 || time<this.time);
    if(!valid || changed || gap){
      this.stop(!valid?'Wi-Fi was interrupted.':changed?'Wi-Fi link or channel changed.':'Readings were interrupted.');
      this.trace=[];this.repeats=0;this.live=false;
    }
    if(!valid)return;
    this.repeats=this.live && this.db===db ? this.repeats+1 : 0;
    this.time=time; this.db=db; this.mhz=mhz; this.network=network;this.live=true;
    this.trace.push({db:db,t:time});
    this.trace=this.trace.filter(x=>time-x.t<=60000);
    if(!this.active)return;
    if(this.phase==='settle'){
      if(moved){this.left=5;return;}
      if(--this.left<=0){this.phase='quiet';this.left=25;}
      return;
    }
    if(moved){this.stop('Phone moved. Keep it on a firm surface and restart.');return;}
    const flag=this.base!==null && Math.abs(db-this.base)>=this.limit;
    this.data.push({t:((time-this.startTime)/1000).toFixed(1),phase:this.phase,db:db,mhz:mhz,flag:flag});
    if(this.phase==='quiet' && --this.left===0){
      const q=this.data.map(x=>x.db);
      this.base=quantile(q,.5);
      this.noise=quantile(q.map(v=>Math.abs(v-this.base)),.9);
      this.limit=Math.max(3,this.noise+2);
      this.phase='walk';this.left=15;
      return 'walk';
    }
    if(this.phase==='walk' && --this.left===0){
      const walk=this.data.filter(x=>x.phase==='walk');
      const high=walk.filter(x=>x.flag).length;
      const span=quantile(walk.map(x=>Math.abs(x.db-this.base)),.9);
      const flat=this.data.every(x=>x.db===this.base);
      this.result={high:high,span:span,flat:flat,clear:high>=3 && this.noise<6};
      this.phase='monitor';this.left=0;
      return 'monitor';
    }
    if(this.phase==='monitor'){
      if(flag && !this.flag)this.events++;
      this.flag=flag;
      if(this.data.length>=1840)this.stop('30-minute monitoring session complete.');
    }
  }
  csv(){
    return 'elapsed_s,phase,rssi_dbm,frequency_mhz,baseline_dbm,threshold_db,flag\n'+this.data.map(x=>
      [x.t,x.phase,x.db,x.mhz,this.base,this.limit,x.phase==='quiet'?'':Number(x.flag)].join(',')
    ).join('\n')+'\n';
  }
}
if(typeof module!=='undefined')module.exports=Meter;
