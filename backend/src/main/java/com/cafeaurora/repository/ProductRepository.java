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
              and (cast(:search as string) is null
                   or lower(p.name) like lower(concat('%', cast(:search as string), '%'))
                   or lower(p.origin) like lower(concat('%', cast(:search as string), '%'))
                   or lower(p.notes) like lower(concat('%', cast(:search as string), '%')))
              and (cast(:roast as string) is null
                   or lower(p.roast) = lower(cast(:roast as string)))
            order by p.name asc
            """)
    List<Product> searchActive(@Param("search") String search, @Param("roast") String roast);

    Optional<Product> findByIdAndActiveTrue(Long id);

    Optional<Product> findBySlug(String slug);
}
