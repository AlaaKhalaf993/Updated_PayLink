package com.paylink.catalog;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.catalog.CatalogDtos.BillerRequest;
import com.paylink.catalog.CatalogDtos.BillerUpdateRequest;
import com.paylink.catalog.CatalogDtos.FieldRequest;
import com.paylink.catalog.CatalogDtos.ServiceRequest;
import com.paylink.catalog.CatalogDtos.ServiceUpdateRequest;
import com.paylink.shared.AdminActorAuthorizationPort;
import com.paylink.shared.AuditLogService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CatalogAdminAuthorizationTest {

    private final BillerRepository billers = mock(BillerRepository.class);
    private final BillerServiceRepository services = mock(BillerServiceRepository.class);
    private final BillerRequiredFieldRepository fields = mock(BillerRequiredFieldRepository.class);
    private final AuditLogService audit = mock(AuditLogService.class);
    private final AdminActorAuthorizationPort authorization =
            mock(AdminActorAuthorizationPort.class);
    private final CatalogAdminService catalog =
            new CatalogAdminService(billers, services, fields, audit, authorization);
    private final UUID customerId = UUID.randomUUID();
    private final UUID billerId = UUID.randomUUID();
    private final UUID serviceId = UUID.randomUUID();

    @BeforeEach
    void customerIsNotAnAdministrator() {
        when(authorization.isAdministrator(customerId)).thenReturn(false);
    }

    @Test
    void rejectsNonAdminForEveryCatalogMutationBeforeChangingDataOrAuditing() {
        BillerRequest addBiller = new BillerRequest(
                "NEW_BILLER", "New Biller", BillerCategory.ELECTRICITY, "REST", "onboard");
        BillerUpdateRequest editBiller = new BillerUpdateRequest(
                "Updated", BillerCategory.ELECTRICITY, "REST", "edit");
        ServiceRequest addService = new ServiceRequest("SERVICE_CODE", "Service", BigDecimal.ONE,
                new BigDecimal("10.00"), "add service");
        ServiceUpdateRequest editService = new ServiceUpdateRequest("Updated Service",
                BigDecimal.ONE, new BigDecimal("10.00"), "edit service");

        assertThatThrownBy(() -> catalog.addBiller(addBiller, customerId))
                .isInstanceOf(CatalogAuthorizationException.class).hasMessageContaining("administrator");
        assertThatThrownBy(() -> catalog.editBiller(billerId, editBiller, customerId))
                .isInstanceOf(CatalogAuthorizationException.class).hasMessageContaining("administrator");
        assertThatThrownBy(() -> catalog.setBillerActive(billerId, false, "disable", customerId))
                .isInstanceOf(CatalogAuthorizationException.class).hasMessageContaining("administrator");
        assertThatThrownBy(() -> catalog.addService(billerId, addService, customerId))
                .isInstanceOf(CatalogAuthorizationException.class).hasMessageContaining("administrator");
        assertThatThrownBy(() -> catalog.editService(serviceId, editService, customerId))
                .isInstanceOf(CatalogAuthorizationException.class).hasMessageContaining("administrator");
        assertThatThrownBy(() -> catalog.setServiceActive(serviceId, false, "disable", customerId))
                .isInstanceOf(CatalogAuthorizationException.class).hasMessageContaining("administrator");
        assertThatThrownBy(() -> catalog.replaceRequiredFields(serviceId,
                List.of(new FieldRequest("meter", "TEXT", true)), "fields", customerId))
                .isInstanceOf(CatalogAuthorizationException.class).hasMessageContaining("administrator");

        verify(billers, never()).save(org.mockito.ArgumentMatchers.any());
        verify(services, never()).save(org.mockito.ArgumentMatchers.any());
        verify(fields, never()).saveAll(org.mockito.ArgumentMatchers.anyList());
        verify(audit, never()).record(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsMissingActorBeforeLookingUpCatalogData() {
        assertThatThrownBy(() -> catalog.setBillerActive(billerId, false, "disable", null))
                .isInstanceOf(CatalogAuthorizationException.class).hasMessageContaining("administrator");

        verify(authorization, never()).isAdministrator(null);
        verify(billers, never()).findById(billerId);
    }
}
