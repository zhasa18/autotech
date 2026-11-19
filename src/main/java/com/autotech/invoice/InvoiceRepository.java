package com.autotech.invoice;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

	Optional<Invoice> findByInvoiceNumber(long invoiceNumber);

	// One query loads everything the invoice page needs, avoiding lazy-loading outside
	// the transaction and N+1 selects.
	@EntityGraph(attributePaths = { "customer", "vehicle", "lineItems" })
	Optional<Invoice> findWithDetailsById(Long id);

}
