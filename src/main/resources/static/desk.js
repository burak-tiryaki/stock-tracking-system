const $=s=>document.querySelector(s), app=$('#app'), modal=$('dialog')
const esc=v=>String(v??'').replace(/[&<>"']/g,c=>'&#'+c.charCodeAt(0)+';')
const money=v=>'₺'+Number(v).toLocaleString('en-US',{minimumFractionDigits:2,maximumFractionDigits:2})
const sum=(rows,i)=>rows.reduce((v,r)=>v+r[i],0)
const logo='<b class="logo"><span>◈</span> Stockroom</b>'
const pages=['Dashboard','Products','Inventory','Sales','Returns','Suppliers','Employees','Reports']
let d={},page=0,timer,busy=false
function notify(msg){
 let n=$('#notice');n.hidden=false;n.textContent=msg;clearTimeout(timer);timer=setTimeout(()=>n.hidden=true,4500)
}
async function send(action,fields={}){
 if(busy)return
 busy=true
 try{
 let res=await fetch('/desk',{method:'POST',headers:{'X-CSRF-TOKEN':$('meta[name=csrf]').content},body:new URLSearchParams({action,version:d.version,...fields})})
 if(res.status===403){location.reload();return}
 if(!res.ok)throw Error()
 let data=await res.json()
 if(data.error){if(modal.open)modal.querySelector('output').textContent=data.error;else notify(data.error);return}
 modal.close();modal.innerHTML='';d=data
 if(!d.user){page=0;app.innerHTML=`<main class="login">${logo}<article><h1>Welcome back</h1><p>Sign in to manage your store.</p><form data-action="login"><label>Username<input name="username" autocomplete="username" required></label><label>Password<input name="password" type="password" autocomplete="current-password" required></label><button>Sign in →</button></form></article></main>`;return}
 if(!d.manager&&[2,5,6,7].includes(page))page=0
 render();if(d.message)notify(d.message)
 }catch{notify('Connection failed. Reload to check the latest data.')}finally{busy=false}
}
const btn=(label,fn,style='')=>`<button class="${style}" onclick="${fn}">${label}</button>`
const tag=(text,warn=false)=>`<em class="${warn?'warn':''}">${text}</em>`
const table=(heads,rows)=>`<div class="scroll"><table><thead><tr>${heads.split('|').map(h=>'<th>'+h+'</th>').join('')}</tr></thead><tbody>${rows.map(row=>'<tr>'+row.map(v=>'<td>'+v+'</td>').join('')+'</tr>').join('')||'<tr><td colspan="12">No records yet</td></tr>'}</tbody></table></div>`
const panel=(title,content,tools='')=>`<article><header><h2>${title}</h2>${tools}</header>${content}</article>`
const stats=items=>'<section>'+items.map(([label,num])=>`<article><small>${label}</small><strong>${num}</strong></article>`).join('')+'</section>'
const active=()=>d.products.filter(p=>p[10])
function render(){
 app.innerHTML=`<aside>${logo}<nav>${pages.map((p,i)=>!d.manager&&[2,5,6,7].includes(i)?'':btn(p,'go('+i+')',page===i?'selected':'')).join('')}</nav><footer>${esc(d.user)}<small>${d.manager?'Manager':'Cashier'}</small>${btn('Sign out',"send('logout')",'ghost')}</footer></aside><main><header><div><small>STORE MANAGEMENT</small><h1>${pages[page]}</h1></div>${page===3?tag('Point of sale'):btn('＋ New sale','go(3)')}</header><div id="body"></div></main>`
 const products=()=>table('Product|Category|Barcode|On hand|Price ex VAT|VAT|Status|',d.products.map((p,i)=>[esc(p[0]),esc(p[1]),esc(p[2]),p[11]+' '+p[3],money(p[6]),p[7]+'%',!p[10]?tag('Inactive',true):p[11]<p[8]?tag('Low stock',true):tag('In stock'),d.manager?btn('Edit','product('+i+')','ghost'):'']))
 const moves=rows=>table('Date|Product|Movement|Change|Employee',rows.map(m=>[m[0],esc(m[1]),esc(m[2]),(m[3]>0?'+':'')+m[3],esc(m[4])]))
 let html=''
 if(page===0){
 let low=active().filter(p=>p[11]<p[8]),today=(d.moves||[]).filter(m=>m[0]===d.today)
 html=stats([['Active products',active().length],['Low stock',low.length],d.manager?['Today’s sales · ex VAT',money(sum(today,5))]:['Cart items',d.cart.length]])+
 panel('Quick actions',btn('Browse products','go(1)','ghost')+btn('Process return','go(4)','ghost')+(d.manager?btn('Record movement','movement()'):''))
 if(low.length)html+=panel('Reorder soon',table('Product|Stock|Minimum',low.map(p=>[esc(p[0]),p[11]+' '+p[3],p[8]])))
 html+=d.manager?panel('Recent activity',moves(d.moves.slice(0,6)),btn('View all →','go(2)','ghost')):panel('Catalog',products())
 }
 if(page===1)html=panel('Product catalog','<input type="search" placeholder="Search by name, category or barcode" oninput="filterRows(this.value)">'+products(),d.manager?btn('＋ Add product','product()'):'')
 if(page===2)html=panel('Stock movements',moves(d.moves),btn('＋ Record movement','movement()'))
 if(page===3)html=panel('Current cart · '+esc(d.customer),table('Product|Quantity|Discount|Total|',d.cart.map((l,i)=>[esc(l[0]),l[1]+' '+l[2],l[4]+'% '+(!d.manager&&l[4]>d.limit&&!l[5]?btn('Approve','approve('+i+')','ghost'):''),money(l[3]),btn('Remove','removeItem('+i+')','ghost')]))+`<header><h2>Total · ${money(sum(d.cart,3))}</h2>${d.cart.length?btn('Checkout','checkout()'):''}</header>`,btn('＋ Add item','addItem()'))
 if(page===4)html=panel('Returnable items',table('Receipt|Product|Remaining|Actions',d.receipts.map((r,i)=>[esc(r[0]),esc(r[2]),r[3]+' '+r[4],btn('Refund','refund('+i+')','ghost')+(d.manager?btn('Cancel sale','cancelSale('+i+')','ghost'):'')])))
 if(page===5)html=panel('Supplier directory',table('Supplier|Phone|',d.suppliers.map(([n,p],i)=>[esc(n),esc(p),btn('Edit','supplier('+i+')','ghost')])),btn('＋ Add supplier','supplier()'))
 if(page===6)html=panel('Team · Store discount limit '+d.limit+'%',table('Employee|Role|Status|',d.employees.map(([n,m,a],i)=>[esc(n),m?'Manager':'Cashier',tag(a?'Active':'Inactive',!a),btn('Edit','employee('+i+')','ghost')])),btn('＋ Add employee','employee()'))
 if(page===7)html=panel('Performance',`<div class="grid"><label>Period<select id="period" onchange="report()"><option>Day</option><option>Week</option><option>Month</option></select></label><label>Date<input id="date" type="date" value="${d.today}" onchange="report()"></label></div><div id="results"></div>`)+panel('Current stock',products())
 $('#body').innerHTML=html;if(page===7)report()
}
function report(){
 let start=new Date($('#date').value+'T00:00:00Z'),p=$('#period').value
 if(isNaN(start))return
 if(p==='Month')start.setUTCDate(1)
 if(p==='Week')start.setUTCDate(start.getUTCDate()-(start.getUTCDay()+6)%7)
 let end=new Date(start)
 if(p==='Month')end.setUTCMonth(end.getUTCMonth()+1);else end.setUTCDate(end.getUTCDate()+(p==='Week'?7:1))
 let rows=d.moves.filter(m=>new Date(m[0])>=start&&new Date(m[0])<end)
 let net=sum(rows,5)
 $('#results').innerHTML=stats([['Sales ex VAT',money(net)],['Gross profit',money(net-sum(rows,6))],['Movements',rows.length]])+table('Date|Product|Activity|Net sales',rows.map(m=>[m[0],esc(m[1]),esc(m[2]),money(m[5])]))
}
function go(i){page=i;send('view')}
function filterRows(q){document.querySelectorAll('tbody tr').forEach(r=>r.hidden=!r.textContent.toLowerCase().includes(q.toLowerCase()))}
const input=(label,value='',type='text',attrs='required')=>[label,type,value,attrs]
const num=(label,v=0,attrs='min="0"')=>input(label,v,'number','required step="any" '+attrs)
const select=(label,values,v=values[0])=>[label,values,v,'']
const yes=(label,v=false)=>select(label,[false,true],v)
const fixed=v=>input('',v,'hidden','')
const id=()=>crypto.randomUUID().slice(0,12)
function form(title,action,fields,submit='Save'){
 modal.innerHTML=`<header><h2>${title}</h2>${btn('×','modal.close()','ghost')}</header><form data-action="${action}"><div class="grid">${fields.map(([label,t,v,attrs],i)=>{
 let name='name="f'+i+'"'
 let control=Array.isArray(t)?`<select ${name}>${t.map(o=>`<option value="${esc(o)}" ${o===v?'selected':''}>${o===true?'Yes':o===false?'No':esc(o)||'None'}</option>`).join('')}</select>`:`<input ${name} type="${t}" value="${esc(v)}" ${attrs}>`
 return t==='hidden'?control:'<label>'+label+control+'</label>'
 }).join('')}</div><output></output><button>${submit}</button></form>`
 modal.showModal()
}
function product(i){
 let p=d.products[i]||['','','','KG',1,false,0,20,0,false,true]
 form(i==null?'Add product':'Edit product','catalog',[input('Name',p[0],'text',i==null?'required':'readonly'),input('Category',p[1]),input('Barcode',p[2],'text',''),select('Base unit',['KG','L','M','M2','PCS'],p[3]),num('Package size',p[4]),yes('Packages only',p[5]),num('Price ex VAT (₺)',p[6]),num('VAT (%)',p[7]),num('Minimum stock',p[8]),yes('Tintable',p[9]),yes('Active',p[10])])
}
function supplier(i){let p=d.suppliers[i]||['',''];form('Supplier','supplier',[input('Name',p[0],'text',i==null?'required':'readonly'),input('Phone',p[1],'tel','')])}
function employee(i){let p=d.employees[i]||['',false,true];form('Employee & store policy','employee',[input('Username',p[0],'text',i==null?'required':'readonly'),input('New password (8+ characters)','','password','required minlength="8"'),yes('Manager',p[1]),yes('Active',p[2]),num('Store discount limit (%)',d.limit)])}
function movement(){
 if(!active().length)return notify('Add an active product first.')
 form('Record movement','move',[fixed(id()),select('Product',active().map(p=>p[0])),num('Quantity in base units',1,''),num('Unit cost (₺)'),select('Supplier',['',...d.suppliers.map(p=>p[0])]),select('Movement',['IN','OUT','ADJUST']),input('Reason (required for adjustments)','','text','')])
}
function addItem(){
 if(!active().length)return notify('No active products.')
 form('Add item','add',[select('Product',active().map(p=>p[0])),num('Quantity',1),select('Unit',[]),num('Discount (%)'),num('Tint cost (₺)'),input('Customer',d.customer,'text','')],'Add to cart')
 let product=$('[name=f0]')
 product.onchange=()=>{
 let p=active().find(p=>p[0]===product.value)
 $('[name=f2]').replaceChildren(...(p[5]?['PACKAGE']:[p[3],{KG:'G',L:'ML',M:'CM'}[p[3]],'PACKAGE'].filter(Boolean)).map(v=>new Option(v,v)))
 };product.onchange()
}
function removeItem(i){send('remove',{f0:i})}
function approve(i){form('Manager approval','approve',[fixed(i),input('Manager username'),input('Password','','password')],'Approve')}
function checkout(){form('Collect '+money(sum(d.cart,3)),'complete',[fixed(id()),select('Payment method',['CASH','CARD','BANK_TRANSFER']),fixed(true)],'Confirm payment received')}
function refund(i){let r=d.receipts[i];form('Refund · '+esc(r[2]),'refund',[fixed(r[0]+'-'+id()),fixed(r[0]),fixed(r[1]),num('Quantity',r[5]?1:r[3]),select('Unit',r[5]?['PACKAGE']:[r[4],'PACKAGE']),input('Reason')],'Confirm refund')}
function cancelSale(i){let r=d.receipts[i];form('Cancel entire sale · '+esc(r[0]),'cancel',[fixed(r[0]),input('Reason'),yes('Goods recovered'),yes('Payment refunded')],'Cancel entire sale')}
document.addEventListener('submit',e=>{
 e.preventDefault()
 let fields=Object.fromEntries(new FormData(e.target))
 if(Object.values(fields).some(x=>x.includes('|'))&&modal.open){modal.querySelector('output').textContent='The | character is reserved.';return}
 send(e.target.dataset.action,fields)
})
send('view')
