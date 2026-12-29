package com.stocktracking;
import java.time.LocalDate;
import static java.lang.Double.parseDouble;
import static java.lang.Integer.parseInt;

public class Commands {
 static boolean yes(String v){
  if(!v.equals("true")&&!v.equals("false"))throw new IllegalArgumentException();
  return v.equals("true");
 }
 public static String execute(Shop s,String a,String cmd){
  String[] x=cmd.split("[|]",-1);
  switch(x[0]){
   case "employee" -> s.employee(a,x[1],x[2],yes(x[3]),yes(x[4]),parseDouble(x[5]));
   case "catalog" -> s.catalog(a,x[1],x[2],x[3],x[4],parseDouble(x[5]),yes(x[6]),parseDouble(x[7]),parseDouble(x[8]),parseDouble(x[9]),yes(x[10]),yes(x[11]));
   case "supplier" -> s.supplier(a,x[1],x[2]);
   case "move" -> s.move(a,x[1],x[2],parseDouble(x[3]),parseDouble(x[4]),x[5],x[6],x[7]);
   case "find" -> {return s.lookup(a,x[1]);}
   case "add" -> {double total=s.add(a,x[1],parseDouble(x[2]),x[3],parseDouble(x[4]),parseDouble(x[5]),x[6]);return "Line "+(s.open.get(a).lines.size()-1)+" | Total TRY "+total;}
   case "approve" -> s.approve(a,parseInt(x[1]),x[2],x[3]);
   case "complete" -> {if(!yes(x[3]))return "Payment pending";return "Paid TRY "+s.complete(a,x[1],x[2],true);}
   case "refund" -> {return "Refund TRY "+s.refund(a,x[1],x[2],parseInt(x[3]),parseDouble(x[4]),x[5],x[6]);}
   case "cancel" -> {return "Cancellation TRY "+s.cancel(a,x[1],x[2],yes(x[3]),yes(x[4]));}
   case "report" -> {
    var date=LocalDate.parse(x[1]);
    var r=s.report(a,date,switch(x[2]){case "day"->1;case "week"->7;case "month"->date.lengthOfMonth();default->throw new IllegalArgumentException();});
    return "Sales excl. VAT "+r.salesExVat()+" | Gross profit TRY "+r.profit()+" | "+r.stock();
   }
   default -> throw new IllegalArgumentException();
  }
  return "Saved";
 }
 public static void main(String[] args){
  var console=System.console();
  var shop=new Shop(System.getenv("STORE_PASSWORD"));
  System.out.println("Enter username, password and command for each request. EOF exits.");
  var in=new java.util.Scanner(System.in);
  while(true)try{
   String user=console==null?(in.hasNextLine()?in.nextLine():null):console.readLine("User: ");
   if(user==null)break;
   String pw=console==null?in.nextLine():new String(console.readPassword("Password: "));
   String cmd=console==null?in.nextLine():console.readLine("Command: ");
   System.out.println(execute(shop,shop.login(user,pw),cmd));
  }catch(IllegalArgumentException|IndexOutOfBoundsException|NullPointerException|java.time.DateTimeException ex){System.out.println("Rejected");}
 }
}
