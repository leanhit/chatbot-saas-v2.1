package com.chatbot.core.payment.plan.service;

import com.chatbot.core.payment.plan.repository.PackageRepository;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

class PackageServicePublicVisibilityTest {

    @Test
    void publicPackageLookupUsesActiveOnlyRepositoryQuery() {
        PackageRepository repository = mock(PackageRepository.class);
        PackageService service = new PackageService(repository);

        service.getActivePackageByPackageId("starter");

        verify(repository).findByPackageIdAndIsActiveTrue("starter");
        verify(repository, never()).findByPackageId("starter");
    }
}
