package com.stocktracking.repository;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ShopRepository extends JpaRepository<Snapshot,Long> {}
