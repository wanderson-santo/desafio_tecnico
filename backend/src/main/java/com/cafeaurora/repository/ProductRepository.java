package com.cafeaurora.repository;

import com.cafeaurora.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @Query("""
            select p from Product p
            where p.active = true
              and (:search is null
                   or lower(p.name) like lower(concat('%', :search, '%'))
                   or lower(p.origin) like lower(concat('%', :search, '%'))
                   or lower(p.notes) like lower(concat('%', :search, '%')))
              and (:roast is null or lower(p.roast) = lower(:roast))
            order by p.name asc
            """)
    List<Product> searchActive(@Param("search") String search, @Param("roast") String roast);

    Optional<Product> findByIdAndActiveTrue(Long id);

    Optional<Product> findBySlug(String slug);
}
