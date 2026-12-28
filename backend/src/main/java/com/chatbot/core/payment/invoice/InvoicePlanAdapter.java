package com.chatbot.core.payment.invoice;

import com.chatbot.core.payment.invoice.port.InvoicePlanPort;
import com.chatbot.core.payment.plan.service.PackageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class InvoicePlanAdapter implements InvoicePlanPort {

    private final PackageService packageService;

    @Override
    public Optional<String> findPackageName(String packageId) {
        return packageService.getPackageByPackageId(packageId)
                .map(packageEntity -> packageEntity.getName());
    }
}
