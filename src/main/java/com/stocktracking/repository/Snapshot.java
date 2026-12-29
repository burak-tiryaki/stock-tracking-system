package com.stocktracking.repository;
import jakarta.persistence.*;
@Entity
public class Snapshot {
 @Id public Long id;
 @Version public Long version;
 public byte[] payload;
}
