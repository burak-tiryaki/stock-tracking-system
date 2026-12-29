package com.stocktracking;
import static com.stocktracking.Shop.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.*;
import java.util.concurrent.*;
import java.time.*;

class StoreTest {
 Shop s=new Shop("adminpass");
 String a="admin", c="desk";
 Product p;
 @BeforeEach void setup(){
  s.employee(a,c,"deskpass",false,true,10);
  p=s.catalog(a,"Paint","Interior","123","KG",3.5,false,200,20,5,true,true);
  s.move(a,"r","Paint",30,100,"","IN","");
 }
 void line(){s.add(c,"Paint",2.5,"KG",10,0,"");}
 void sold(){line();s.complete(c,"s","CARD",true);}
 @Test void tc01(){assertEquals(7,UnitConverter.base(p,2,"PACKAGE"));}
 @Test void tc02(){assertEquals(113.3333,AverageCostCalculator.average(3400,30));}
 @Test void tc03(){assertEquals(new Amount(450,90,540),PricingCalculator.calculate(2.5,200,10,20));}
 @Test void tc04(){assertTrue(s.store.requiresApproval(15));}
 @Test void tc05(){p.change(-28);assertThrows(IllegalArgumentException.class,()->p.change(-3));assertEquals(2,p.stock);}
 @Test void tc06(){assertThrows(IllegalArgumentException.class,()->s.move(a,"x","Paint",1,0,"","ADJUST",""));assertEquals(1,s.moves.size());}
 @Test void tc07(){sold();s.complete(c,"s","CARD",true);assertEquals(2,s.moves.size());assertEquals(1,s.sales.size());}
 @Test void tc08() throws Exception {
  s.move(a,"out","Paint",29,0,"","OUT","");
  for(String u:new String[]{a,c})s.add(u,"Paint",1,"KG",0,0,"");
  var gate=new CyclicBarrier(2);
  try(var pool=Executors.newFixedThreadPool(2)){
   var jobs=java.util.stream.Stream.of(a,c).map(u->pool.submit(()->{
    gate.await();try{s.complete(u,u,"CASH",true);return 1;}catch(IllegalArgumentException ex){return 0;}
   })).toList();
   assertEquals(1,jobs.get(0).get()+jobs.get(1).get());
  }
  assertEquals(0,p.stock);
 }
 @Test void tc09(){line();assertThrows(IllegalArgumentException.class,()->s.complete(c,"s","CARD",false));assertEquals(30,p.stock);assertTrue(s.open.containsKey(c));}
 double back(double q){return s.refund(c,"b"+q,"s",0,q,"KG","wrong colour");}
 @Test void tc10(){sold();assertEquals(216,back(1));assertEquals(28.5,p.stock);}
 @Test void tc11(){p.only=true;s.add(c,"Paint",1,"PACKAGE",0,0,"");s.complete(c,"s","CASH",true);assertThrows(IllegalArgumentException.class,()->s.refund(c,"x","s",0,.5,"PACKAGE","error"));assertEquals(26.5,p.stock);}
 @Test void tc12(){sold();back(1);assertThrows(IllegalArgumentException.class,()->back(2));assertEquals(28.5,p.stock);}
 double cancel(boolean ok){return s.cancel(a,"s","error",ok,true);}
 @Test void tc13(){sold();back(1);assertThrows(IllegalArgumentException.class,()->cancel(false));assertEquals(28.5,p.stock);}
 @Test void tc14(){sold();back(1);assertEquals(324,cancel(true));assertEquals(30,p.stock);}
 @Test void tc15(){sold();cancel(true);assertThrows(IllegalArgumentException.class,()->cancel(true));assertEquals(3,s.moves.size());}
 @Test void tc16(){assertThrows(IllegalArgumentException.class,()->s.report(c,LocalDate.now(),1));}
 @Test void approval(){s.add(c,"Paint",1,"KG",15,5,"Sam");assertThrows(IllegalArgumentException.class,()->s.complete(c,"s","CASH",true));s.approve(c,0,a,"adminpass");s.complete(c,"s","CASH",true);assertEquals(65,s.report(a,LocalDate.now(),1).profit());}
 @Test void lookup(){s.supplier(a,"Source","555");s.move(a,"y","Paint",10,200,"Source","IN","");assertEquals(125,s.find(c,"123").cost());}
 @Test void login(){assertThrows(IllegalArgumentException.class,()->s.login(c,"bad"));assertEquals(c,s.login(c,"deskpass"));}
}
