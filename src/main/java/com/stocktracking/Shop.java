package com.stocktracking;
import java.util.*;
import java.time.*;
import java.math.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import java.io.Serializable;

public class Shop implements Serializable {
 static void check(boolean ok){if(!ok)throw new IllegalArgumentException("Invalid request or access denied");}
 static double round(double v,int n){return BigDecimal.valueOf(v).setScale(n,RoundingMode.HALF_UP).doubleValue();}
 static double money(double v){return round(v,2);}
 static boolean rate(double v){return v>=0 && v<=100;}
 static String hash(String password,String salt){
  try{return Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
   .generateSecret(new PBEKeySpec(password.toCharArray(),salt.getBytes(java.nio.charset.StandardCharsets.UTF_8),600000,256)).getEncoded());}
  catch(GeneralSecurityException e){throw new IllegalStateException(e);}
 }
 record Employee(String salt,String digest,boolean manager,boolean active) implements Serializable {}
 static class Store implements Serializable {
  double limit;
  boolean requiresApproval(double discount){return discount>limit;}
 }
 record Category(String name) implements Serializable {}
 record Customer(String name) implements Serializable {}
 record Supplier(String name,String phone) implements Serializable {}
 static class Product implements Serializable {
  String name,barcode,unit;
  Category category;
  boolean only,tintable,active;
  double pack,price,vat,min,stock,spent,received;
  void change(double q){double next=round(stock+q,6);check(next>=0);stock=next;}
  double cost(){return received==0?0:AverageCostCalculator.average(spent,received);}
 }
 static class AverageCostCalculator {
  static double average(double spent,double received){return round(spent/received,4);}
 }
 static class UnitConverter {
  static double base(Product p,double q,String u){
   check(q>0 && Double.isFinite(q));
   if(u.equals("PACKAGE")){check(q==Math.floor(q));return round(q*p.pack,6);}
   check(!p.only);
   if(u.equals(p.unit)){check(!u.equals("PCS")||q==Math.floor(q));return q;}
   return switch(p.unit+"/"+u){
    case "KG/G","L/ML" -> q/1000;
    case "M/CM" -> q/100;
    default -> throw new IllegalArgumentException("Unit mismatch");
   };
  }
 }
 record Amount(double net,double vat,double total) implements Serializable {}
 static class PricingCalculator {
  static Amount calculate(double q,double price,double discount,double vat){
   double net=money(q*price*(100-discount)/100), tax=money(net*vat/100);
   return new Amount(net,tax,money(net+tax));
  }
 }
 record StockMovement(LocalDate date,String actor,String key,String product,double delta,
  double cost,double vat,String supplier,String reason,double revenue,double expense) implements Serializable {}
 record SaleReturn(String sale,int index,double quantity,double refund,String reason,String actor) implements Serializable {}
 static class SaleLine implements Serializable {
  Product product;
  String approver;
  Amount amount;
  double qty,price,discount,vat,cost,tint,returned,paid,netBack;
  double remaining(){return round(qty-returned,6);}
  double reverse(double q){
   check(q>0 && q<=remaining());
   double value=q==remaining()?money(amount.total-paid):Math.min(money(amount.total-paid),money(amount.total*q/qty));
   returned=round(returned+q,6);paid=money(paid+value);return value;
  }
 }
 static class Sale implements Serializable {
  String actor,payment,status="OPEN",cancelledBy;
  Instant cancelledAt;
  Customer customer;
  List<SaleLine> lines=new ArrayList<>();
  double total(){return money(lines.stream().mapToDouble(x->x.amount.total).sum());}
 }
 final Store store=new Store();
 final Map<String,Employee> users=new HashMap<>();
 final Map<String,Product> products=new HashMap<>();
 final Map<String,Supplier> suppliers=new HashMap<>();
 final Map<String,Sale> open=new HashMap<>(),sales=new HashMap<>();
 final Map<String,SaleReturn> returns=new HashMap<>();
 final List<StockMovement> moves=new ArrayList<>();
 final Set<String> keys=new HashSet<>();
 public Shop(String password){save("admin",password,true,true);}
 void save(String u,String pw,boolean manager,boolean active){
  check(!u.isBlank()&&pw.length()>=8);String salt=UUID.randomUUID().toString();
  users.put(u,new Employee(salt,hash(pw,salt),manager,active));
 }
 Employee access(String u,boolean manager){
  Employee e=users.get(u);check(e!=null&&e.active&&(!manager||e.manager));return e;
 }
 public String login(String u,String pw){Employee e=access(u,false);check(e.digest.equals(hash(pw,e.salt)));return u;}
 public void employee(String a,String u,String pw,boolean manager,boolean active,double limit){
  access(a,true);check(rate(limit)&&(!u.equals(a)||manager&&active));save(u,pw,manager,active);store.limit=limit;
 }
 public Product catalog(String a,String name,String category,String barcode,String unit,double pack,
  boolean only,double price,double vat,double minimum,boolean tintable,boolean active){
  access(a,true);check(!name.isBlank()&&!category.isBlank()&&pack>=.000001&&price>=0&&rate(vat)&&minimum>=0);
  check(Set.of("KG","L","M","M2","PCS").contains(unit)&&(!unit.equals("PCS")||pack==Math.floor(pack)));
  check(barcode.isBlank()||products.values().stream().noneMatch(x->!x.name.equals(name)&&x.barcode.equals(barcode)));
  Product p=products.getOrDefault(name,new Product());
  check(p.unit==null||p.unit.equals(unit)&&p.pack==pack&&p.only==only);
  p.name=name;p.category=new Category(category);p.barcode=barcode;p.unit=unit;p.pack=pack;p.only=only;
  p.price=price;p.vat=vat;p.min=minimum;p.tintable=tintable;p.active=active;products.put(name,p);return p;
 }
 public void supplier(String a,String name,String phone){access(a,true);check(!name.isBlank());suppliers.put(name,new Supplier(name,phone));}
 public Product find(String a,String key){
  access(a,false);Product p=products.get(key);
  if(p==null&&!key.isBlank())p=products.values().stream().filter(x->x.barcode.equals(key)).findFirst().orElse(null);
  check(p!=null&&p.active);return p;
 }
 public String lookup(String a,String key){
  Product p=find(a,key);return p.name+" | "+p.stock+" "+p.unit+" | TRY "+p.price+" excl. VAT / "+money(p.price*(1+p.vat/100))+" incl. VAT"+(p.stock<p.min?" | LOW":"");
 }
 class InventoryService {
  void post(String a,String id,Product p,double delta,double cost,double vat,String supplier,String reason,double revenue,double expense){
   p.change(delta);moves.add(new StockMovement(LocalDate.now(),a,id,p.name,delta,cost,vat,supplier,reason,revenue,expense));
  }
 }
 public synchronized void move(String a,String id,String name,double q,double cost,String supplier,String type,String reason){
  access(a,true);check(!id.isBlank());if(keys.contains(id))return;
  Product p=find(a,name);check(q!=0&&round(q,6)==q&&(!p.unit.equals("PCS")||q==Math.floor(q)));
  boolean in=type.equals("IN");
  check(type.equals("ADJUST")?!reason.isBlank():q>0&&(in||type.equals("OUT")));
  check(cost>=0&&(supplier.isBlank()||suppliers.containsKey(supplier)));
  new InventoryService().post(a,id,p,type.equals("OUT")?-q:q,cost,p.vat,supplier,type+" "+reason,0,0);
  if(in){p.received+=q;p.spent+=q*cost;}keys.add(id);
 }
 public double add(String a,String name,double q,String unit,double discount,double tint,String customer){
  Product p=find(a,name);check(rate(discount)&&tint>=0&&(tint==0||p.tintable));
  SaleLine l=new SaleLine();l.product=p;l.qty=UnitConverter.base(p,q,unit);check(l.qty>0&&round(l.qty,6)==l.qty);
  l.price=p.price;l.vat=p.vat;l.discount=discount;l.tint=tint;
  l.amount=PricingCalculator.calculate(l.qty,l.price,discount,l.vat);
  Sale sale=open.computeIfAbsent(a,k->new Sale());sale.actor=a;
  if(!customer.isBlank())sale.customer=new Customer(customer);
  sale.lines.add(l);return sale.total();
 }
 public void approve(String a,int index,String manager,String password){
  access(a,false);access(login(manager,password),true);open.get(a).lines.get(index).approver=manager;
 }
 class CheckoutService {
  void validate(Sale sale,boolean manager){
   Map<Product,Double> demand=new HashMap<>();
   for(var l:sale.lines){
    check(l.product.active&&(manager||!store.requiresApproval(l.discount)||l.approver!=null));
    check(round(demand.merge(l.product,l.qty,Double::sum),6)<=l.product.stock);
   }
  }
 }
 public synchronized double complete(String a,String id,String method,boolean confirmed){
  boolean manager=access(a,false).manager;check(confirmed&&!id.isBlank()&&Set.of("CARD","CASH","BANK_TRANSFER").contains(method));
  if(sales.containsKey(id)){Sale old=sales.get(id);check(old.actor.equals(a));return old.total();}
  Sale sale=open.get(a);check(sale!=null&&!keys.contains(id));new CheckoutService().validate(sale,manager);
  for(var l:sale.lines){
   l.cost=l.product.cost();if(manager&&store.requiresApproval(l.discount))l.approver=a;
   new InventoryService().post(a,id,l.product,-l.qty,l.cost,l.vat,"","SALE",l.amount.net,l.qty*l.cost+l.tint);
  }
  sale.payment=method;sale.status="COMPLETED";sales.put(id,sale);open.remove(a);keys.add(id);return sale.total();
 }
 class ReversalService {
  double restore(String a,String id,SaleLine l,double q,String reason){
   double value=l.reverse(q);
   double net=money(l.amount.net*l.returned/l.qty);
   new InventoryService().post(a,id,l.product,q,l.cost,l.vat,"",reason,l.netBack-net,-l.cost*q);
   l.netBack=net;return value;
  }
 }
 Sale completed(String id){Sale s=sales.get(id);check(s!=null&&s.status.equals("COMPLETED"));return s;}
 public synchronized double refund(String a,String id,String sale,int i,double q,String unit,String reason){
  access(a,false);check(!reason.isBlank()&&!id.isBlank());
  if(returns.containsKey(id)){SaleReturn r=returns.get(id);check(r.actor.equals(a)&&r.sale.equals(sale)&&r.index==i);return r.refund;}
  check(!keys.contains(id));SaleLine l=completed(sale).lines.get(i);double base=UnitConverter.base(l.product,q,unit);
  check(round(base,6)==base);double value=new ReversalService().restore(a,id,l,base,"RETURN "+reason);
  returns.put(id,new SaleReturn(sale,i,base,value,reason,a));keys.add(id);return value;
 }
 public synchronized double cancel(String a,String sale,String reason,boolean recovered,boolean refunded){
  access(a,true);check(recovered&&refunded&&!reason.isBlank());Sale s=completed(sale);double value=0;
  for(var l:s.lines)if(l.remaining()>0)value+=new ReversalService().restore(a,sale,l,l.remaining(),"CANCEL "+reason);
  s.cancelledAt=Instant.now();s.cancelledBy=a;s.status="CANCELLED";return money(value);
 }
 public record Report(double salesExVat,double profit,List<String> stock) implements Serializable {}
 public Report report(String a,LocalDate from,int days){
  access(a,true);check(days>0);double net=0,expense=0;
  for(var m:moves)if(!m.date.isBefore(from)&&m.date.isBefore(from.plusDays(days))){net+=m.revenue;expense+=m.expense;}
  return new Report(money(net),money(net-expense),products.values().stream().filter(p->p.active).map(p->lookup(a,p.name)).toList());
 }
}
