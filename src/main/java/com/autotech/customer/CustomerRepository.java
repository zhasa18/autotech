package com.autotech.customer;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

	/**
	 * Customers whose name, phone or email matches the case-insensitive LIKE pattern
	 * (escaped with !), or whose phone contains {@code digits} once punctuation is
	 * removed. Empty {@code digits} skips that second check. Vehicles are counted in the
	 * same query.
	 */
	@Query("""
			select new com.autotech.customer.CustomerSearchResult(c.id, c.name, c.phone, c.email, c.address,
					(select count(v.id) from Vehicle v where v.customer = c), c.version)
			from Customer c
			where lower(c.name) like lower(:pattern) escape '!'
					or lower(c.phone) like lower(:pattern) escape '!'
					or lower(c.email) like lower(:pattern) escape '!'
					or (:digits <> ''
							and cast(function('regexp_replace', c.phone, '[^0-9]', '', 'g') as string)
									like concat('%', :digits, '%'))
			order by lower(c.name), c.id
			""")
	List<CustomerSearchResult> search(@Param("pattern") String pattern, @Param("digits") String digits, Limit limit);

}
