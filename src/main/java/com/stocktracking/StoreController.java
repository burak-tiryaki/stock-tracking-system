package com.stocktracking;

import com.stocktracking.repository.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.io.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Controller
public class StoreController {
 private final ShopRepository repo;
 public StoreController(ShopRepository repo){this.repo=repo;}

 @GetMapping("/") public String form(){return "store";}

 private Shop read(Snapshot row) throws IOException,ClassNotFoundException {
  if(row.payload==null)return new Shop(System.getenv("STORE_PASSWORD"));
  try(var in=new ObjectInputStream(new ByteArrayInputStream(row.payload))){
   in.setObjectInputFilter(ObjectInputFilter.Config.createFilter("maxdepth=32;com.stocktracking.*;java.base/*;!*"));
   return (Shop)in.readObject();
  }
 }
 private void save(Snapshot row,Shop shop)throws IOException{
  var buffer=new ByteArrayOutputStream();
  try(var out=new ObjectOutputStream(buffer)){out.writeObject(shop);}
  row.id=1L;row.payload=buffer.toByteArray();repo.saveAndFlush(row);
 }

 @PostMapping("/desk") @ResponseBody @Transactional
 public Map<String,Object> desk(@RequestParam String action,
   @RequestParam Map<String,String> fields,HttpSession session,HttpServletRequest request)throws Exception{
  if(action.equals("logout")){session.invalidate();return Map.of();}
  String user=(String)session.getAttribute("user");
  if(user==null&&!action.equals("login"))return Map.of();
  Snapshot row=repo.findById(1L).orElseGet(Snapshot::new);
  Shop shop=read(row);
  String message="";
  try{
   if(action.equals("login")){
    user=shop.login(fields.get("username"),fields.get("password"));
    request.changeSessionId();
    if(row.payload==null)save(row,shop);
    session.setAttribute("user",user);
    session.setAttribute("stamp",shop.users.get(user).salt());
   }
   var employee=shop.users.get(user);
   if(employee==null||!employee.active()||!employee.salt().equals(session.getAttribute("stamp"))){
    session.invalidate();return Map.of();
   }
   if(!Set.of("login","view").contains(action)){
    Shop.check(Objects.equals(fields.get("version"),String.valueOf(row.version)));
    if(action.equals("remove")){
     var cart=shop.open.get(user);
     cart.lines.remove(Integer.parseInt(fields.get("f0")));
     if(cart.lines.isEmpty())shop.open.remove(user);
     message="Item removed";
    }else{
     Shop.check(Set.of("employee","catalog","supplier","move","add","approve","complete","refund","cancel").contains(action));
     StringJoiner command=new StringJoiner("|").add(action);
     for(int i=0;fields.containsKey("f"+i);i++){
      String value=fields.get("f"+i);
      Shop.check(!value.contains("|")&&!value.matches("[+-]?(Infinity|NaN)"));
      command.add(value);
     }
     message=Commands.execute(shop,user,command.toString());
     if(action.equals("complete"))message+=" · Receipt "+fields.get("f0");
    }
    save(row,shop);
    session.setAttribute("stamp",shop.users.get(user).salt());
   }
  }catch(IllegalArgumentException|NullPointerException|IndexOutOfBoundsException ex){
   return Map.of("error",action.equals("login")?"Check your username and password.":!Objects.equals(fields.get("version"),String.valueOf(row.version))?"Data changed. Refresh the page before retrying.":"Check stock, units, permissions and required fields.");
  }
  return view(shop,user,row.version,message);
 }

 private Map<String,Object> view(Shop s,String user,Long version,String message){
  boolean manager=s.access(user,false).manager();
  var data=new HashMap<String,Object>();
  data.put("user",user);data.put("manager",manager);data.put("message",message);
  data.put("version",version);data.put("today",LocalDate.now().toString());
  data.put("limit",s.store.limit);
  data.put("products",s.products.values().stream().filter(p->manager||p.active).map(p->
   List.of(p.name,p.category.name(),p.barcode,p.unit,p.pack,p.only,p.price,p.vat,p.min,p.tintable,p.active,p.stock)).toList());
  if(manager){
   data.put("employees",s.users.entrySet().stream().map(e->List.of(e.getKey(),e.getValue().manager(),e.getValue().active())).toList());
   data.put("suppliers",s.suppliers.values().stream().map(v->List.of(v.name(),v.phone())).toList());
   data.put("moves",s.moves.reversed().stream().map(m->List.of(m.date().toString(),m.product(),m.reason(),m.delta(),m.actor(),m.revenue(),m.expense(),m.key())).toList());
  }
  var cart=s.open.getOrDefault(user,new Shop.Sale());
  data.put("cart",cart.lines.stream().map(l->List.of(l.product.name,l.qty,l.product.unit,l.amount.total(),l.discount,l.approver!=null)).toList());
  data.put("customer",cart.customer==null?"":cart.customer.name());
  var receipts=new ArrayList<Object>();
  s.sales.forEach((id,sale)->{
   if(!sale.status.equals("COMPLETED"))return;
   for(int i=0;i<sale.lines.size();i++){
    var l=sale.lines.get(i);
    if(l.remaining()>0)receipts.add(List.of(id,i,l.product.name,l.remaining(),l.product.unit,l.product.only,l.product.pack));
   }
  });
  data.put("receipts",receipts);
  return data;
 }
}
