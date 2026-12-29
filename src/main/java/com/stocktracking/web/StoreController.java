package com.stocktracking.web;
import java.io.*;
import com.stocktracking.*;
import com.stocktracking.repository.*;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.ui.Model;

@Controller
public class StoreController {
 private final ShopRepository repo;
 public StoreController(ShopRepository repo){this.repo=repo;}
 @GetMapping("/") public String form(){return "store";}
 @PostMapping("/") @Transactional
 public String submit(@RequestParam String username,@RequestParam String password,
                      @RequestParam String command,Model model) throws Exception {
  Snapshot row=repo.findById(1L).orElseGet(Snapshot::new);
  Shop shop;
  if(row.payload==null)shop=new Shop(System.getenv("STORE_PASSWORD"));
  else try(var in=new ObjectInputStream(new ByteArrayInputStream(row.payload))){
   in.setObjectInputFilter(ObjectInputFilter.Config.createFilter("maxdepth=32;com.stocktracking.*;java.base/*;!*"));
   shop=(Shop)in.readObject();
  }
  try{
   String result=Commands.execute(shop,shop.login(username,password),command);
   var buffer=new ByteArrayOutputStream();
   try(var out=new ObjectOutputStream(buffer)){out.writeObject(shop);}
   row.id=1L;row.payload=buffer.toByteArray();repo.saveAndFlush(row);
   model.addAttribute("result",result);
  }catch(IllegalArgumentException|NullPointerException|IndexOutOfBoundsException|java.time.DateTimeException ex){
   model.addAttribute("result","Rejected. Check credentials, fields and store rules.");
  }
  return "store";
 }
}
