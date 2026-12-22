package com.paylink.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.accounts.domain.Account;
import com.paylink.accounts.domain.enums.Role;
import com.paylink.accounts.port.out.AccountRepositoryPort;
import com.paylink.catalog.CatalogDtos.BillerRequest;
import com.paylink.catalog.CatalogDtos.BillerUpdateRequest;
import com.paylink.catalog.CatalogDtos.FieldRequest;
import com.paylink.catalog.CatalogDtos.FieldsRequest;
import com.paylink.catalog.CatalogDtos.ServiceRequest;
import com.paylink.catalog.CatalogDtos.ServiceUpdateRequest;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "paylink.payments.enabled=false")
@Transactional
class CatalogAdminIntegrationTest {

    @Autowired
    private CatalogAdminService admin;
    @Autowired
    private CatalogQueryService query;
    @Autowired
    private AccountRepositoryPort accounts;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;

    @Test
    void adminCrudIsAuditedAndCustomerHeaderCannotMutateCatalog() {
        Account actor = account(Role.ADMIN);
        String code = "TEST_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10)
                .toUpperCase();
        BillerRequest create = new BillerRequest(code, "Person One Test " + UUID.randomUUID(),
                BillerCategory.WATER, "REST", "onboard for test");
        var biller = admin.addBiller(create, actor.getId());
        String serviceCode = "TEST_SERVICE_" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 8).toUpperCase();
        var service = admin.addService(biller.id(),
                new ServiceRequest(serviceCode, "Water account", new BigDecimal("5.00"),
                        new BigDecimal("1000.00"), "add service"), actor.getId());
        assertThat(biller.code()).isEqualTo(code);
        assertThat(service.code()).isEqualTo(serviceCode);
        admin.replaceRequiredFields(service.id(), List.of(
                new FieldRequest("accountNumber", "TEXT", true)), "define fields", actor.getId());
        admin.editBiller(biller.id(), new BillerUpdateRequest(create.name() + " Updated",
                BillerCategory.WATER, "REST", "rename"), actor.getId());
        admin.editService(service.id(), new ServiceUpdateRequest("Water account updated",
                new BigDecimal("10.00"), new BigDecimal("900.00"), "edit service"), actor.getId());
        entityManager.flush();

        var visibleServices = query.listServices(biller.id());
        assertThat(visibleServices).singleElement().satisfies(view -> {
            assertThat(view.name()).isEqualTo("Water account updated");
            assertThat(view.requiredFields()).singleElement()
                    .satisfies(field -> assertThat(field.name()).isEqualTo("accountNumber"));
        });

        long auditCount = auditCount(actor.getId(), biller.id())
                + auditCount(actor.getId(), service.id());
        assertThat(auditCount).isEqualTo(5);

        Account customer = account(Role.CUSTOMER);
        entityManager.flush();
        long countBefore = jdbc.queryForObject("SELECT COUNT(*) FROM billers", Long.class);
        assertThatThrownBy(() -> admin.addBiller(new BillerRequest("UNAUTHORIZED_"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase(),
                "Unauthorized " + UUID.randomUUID(), BillerCategory.ELECTRICITY, "REST",
                "customer attempt"), customer.getId()))
                .isInstanceOf(CatalogAuthorizationException.class)
                .hasMessageContaining("administrator account");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM billers", Long.class))
                .isEqualTo(countBefore);
        assertThat(auditCount(customer.getId(), null)).isZero();

        admin.setServiceActive(service.id(), false, "disable", actor.getId());
        admin.setBillerActive(biller.id(), false, "disable", actor.getId());
        entityManager.flush();
        assertThatThrownBy(() -> query.listServices(biller.id()))
                .isInstanceOf(CatalogNotFoundException.class);
        assertThatThrownBy(() -> query.getService(service.id()))
                .isInstanceOf(CatalogNotFoundException.class);
        assertThat(auditCount(actor.getId(), service.id())).isEqualTo(4);
        assertThat(auditCount(actor.getId(), biller.id())).isEqualTo(3);
    }

    private Account account(Role role) {
        String unique = UUID.randomUUID().toString();
        return accounts.save(new Account("Catalog Test " + role, "+" + role.ordinal()
                + unique.replace("-", "").substring(0, 10),
                "catalog-" + role + "-" + unique + "@test.local", "hash", role));
    }

    private long auditCount(UUID actor, UUID entityId) {
        if (entityId == null) {
            return jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE actor_account_id = ?",
                    Long.class, actor);
        }
        return jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE actor_account_id = ? "
                + "AND entity_id = ?", Long.class, actor, entityId);
    }
}
