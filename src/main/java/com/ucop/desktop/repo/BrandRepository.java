package com.ucop.desktop.repo;

import com.ucop.desktop.domain.Brand;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BrandRepository extends JpaRepository<Brand, Integer> {
    List<Brand> findAllByOrderByBrandNameAsc();
    Optional<Brand> findByBrandNameIgnoreCase(String brandName);
}
