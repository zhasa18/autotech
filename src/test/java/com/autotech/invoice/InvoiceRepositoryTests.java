package com.autotech.invoice;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.autotech.TestcontainersConfiguration;
import com.autotech.customer.Customer;
import com.autotech.customer.CustomerRepository;
import com.autotech.vehicle.Vehicle;
import com.autotech.vehicle.VehicleRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class InvoiceRepositoryTests {

	private final CustomerRepository customerRepository;

	private final VehicleRepository vehicleRepository;

	private final InvoiceRepository invoiceRepository;

	private final EntityManager entityManager;

	@Autowired
	InvoiceRepositoryTests(CustomerRepository customerRepository, VehicleRepository vehicleRepository,
			InvoiceRepository invoiceRepository, EntityManager entityManager) {
		this.customerRepository = customerRepository;
		this.vehicleRepository = vehicleRepository;
		this.invoiceRepository = invoiceRepository;
		this.entityManager = entityManager;
	}

	private Customer saveCustomer() {
		return customerRepository.save(new Customer("Jordan Example", null, null, null));
	}

	private Invoice saveEmptyInvoice(Customer customer) {
		var invoice = invoiceRepository.save(new Invoice(customer, null, LocalDate.of(2026, 1, 15), null, null, null));
		entityManager.flush();
		return invoice;
	}

	@Test
	void savedInvoiceReloadsWithLineItemsTotalsAndGeneratedFields() {
		var customer = saveCustomer();
		var vehicle = vehicleRepository
			.save(new Vehicle(customer, 2015, "Honda", "Accord", "ABC123", "1HGCM82633A004352"));
		var invoice = new Invoice(customer, vehicle, LocalDate.of(2026, 1, 15), 120000, "CASH", null);
		invoice.addLineItem(LineItemType.PART, "Front bumper cover", new BigDecimal("2"), 4599);
		invoice.addLineItem(LineItemType.LABOR, "Body work", new BigDecimal("1.5"), 8533);
		invoice.recordPayment(5000);

		var saved = invoiceRepository.save(invoice);
		entityManager.flush();
		var invoiceNumber = saved.getInvoiceNumber();
		entityManager.clear();

		assertThat(invoiceNumber).isNotNull().isGreaterThanOrEqualTo(1001L);
		var reloaded = invoiceRepository.findByInvoiceNumber(invoiceNumber);
		assertThat(reloaded).isPresent();
		var found = reloaded.get();
		assertThat(found.getCreatedAt()).isNotNull();
		assertThat(found.getLineItems()).hasSize(2);
		assertThat(found.getLineItems()).extracting(LineItem::getDescription)
			.containsExactly("Front bumper cover", "Body work");
		assertThat(found.getLineItems()).extracting(LineItem::getType)
			.containsExactly(LineItemType.PART, LineItemType.LABOR);
		assertThat(found.getLineItems().get(1).getQuantity()).isEqualByComparingTo(new BigDecimal("1.5"));

		var totals = found.totals();
		assertThat(totals.partsCents()).isEqualTo(9198);
		assertThat(totals.laborCents()).isEqualTo(12800);
		assertThat(totals.totalCents()).isEqualTo(21998);
		assertThat(totals.amountPaidCents()).isEqualTo(5000);
		assertThat(totals.balanceCents()).isEqualTo(16998);
	}

	@Test
	void invoiceNumbersAreDistinctAndIncreasing() {
		var customer = saveCustomer();

		var first = saveEmptyInvoice(customer);
		var second = saveEmptyInvoice(customer);

		assertThat(first.getInvoiceNumber()).isNotNull();
		assertThat(second.getInvoiceNumber()).isNotNull().isGreaterThan(first.getInvoiceNumber());
	}

	@Test
	void findByInvoiceNumberReturnsEmptyForUnknownNumber() {
		assertThat(invoiceRepository.findByInvoiceNumber(999_999_999L)).isEmpty();
	}

}
