package com.chatbot.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "com.chatbot", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule facebookIndependent =
            noClasses().that().resideInAPackage("..spokes.facebook..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..spokes.minio..", "..spokes.social..",
                            "..spokes.marketplace..", "..spokes.pennyllm..",
                            "..spokes.webchat..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule minioIndependent =
            noClasses().that().resideInAPackage("..spokes.minio..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..spokes.facebook..", "..spokes.social..",
                            "..spokes.marketplace..", "..spokes.pennyllm..",
                            "..spokes.webchat..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule socialIndependent =
            noClasses().that().resideInAPackage("..spokes.social..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..spokes.facebook..", "..spokes.minio..",
                            "..spokes.marketplace..", "..spokes.pennyllm..",
                            "..spokes.webchat..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule marketplaceIndependent =
            noClasses().that().resideInAPackage("..spokes.marketplace..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..spokes.facebook..", "..spokes.minio..",
                            "..spokes.social..", "..spokes.pennyllm..",
                            "..spokes.webchat..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule pennyllmIndependent =
            noClasses().that().resideInAPackage("..spokes.pennyllm..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..spokes.facebook..", "..spokes.minio..",
                            "..spokes.social..", "..spokes.marketplace..",
                            "..spokes.webchat..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule webchatIndependent =
            noClasses().that().resideInAPackage("..spokes.webchat..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..spokes.facebook..", "..spokes.minio..",
                            "..spokes.social..", "..spokes.marketplace..",
                            "..spokes.pennyllm..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule coreIndependentOfSpokes =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core..")
                    .should().dependOnClassesThat().resideInAPackage("com.chatbot.spokes..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule coreAndSpokesIndependentOfConfig =
            noClasses()
                    .that().resideInAnyPackage("com.chatbot.core..", "com.chatbot.spokes..")
                    .should().dependOnClassesThat().resideInAPackage("com.chatbot.config..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule userIndependentOfMembership =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.user..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.membership..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule userIndependentOfIdentity =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.user..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.identity..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule userIndependentOfPayment =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.user..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.payment..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule paymentIndependentOfTenant =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.payment..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.tenant..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule pennyIndependentOfTenant =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.penny..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.tenant..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule tenantIndependentOfTenantGrpc =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.tenant..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.tenantgrpc..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule userIndependentOfTenant =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.user..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.tenant..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule tenantControllersDoNotDependOnMessagePersistence =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.tenant.controller..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.chatbot.core.message.store.model..",
                            "com.chatbot.core.message.store.repository..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule tenantIndependentOfMessage =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.tenant..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.message..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule tenantIndependentOfMembership =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.tenant..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.membership..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule membershipIndependentOfMessage =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.membership..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.message..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule messageIndependentOfNotification =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.message..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.notification..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule messageIndependentOfWebchat =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.message..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.webchat..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule addressIndependentOfTenant =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.address..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.tenant..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule addressIndependentOfUser =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.address..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.user..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule aiIndependentOfTenant =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.ai..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.tenant..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule customerIndependentOfTenant =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.customer..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.tenant..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule tenantGrpcIndependentOfIdentity =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.tenantgrpc..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.identity..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule sharedIndependentOfCore =
            noClasses()
                    .that().resideInAPackage("com.chatbot.shared..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule sharedIndependentOfSpokes =
            noClasses()
                    .that().resideInAPackage("com.chatbot.shared..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.spokes..")
                    .allowEmptyShould(true);

    // Cross-subdomain isolation: rules/kb/escalation/providers không được phụ thuộc lẫn nhau.
    // Intra-subdomain (vd rules.dto -> rules.model) là layering bình thường, không cấm.
    @ArchTest
    static final ArchRule pennyRulesIsolation =
            noClasses().that().resideInAPackage("com.chatbot.core.penny.rules..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.chatbot.core.penny.kb..",
                            "com.chatbot.core.penny.escalation..",
                            "com.chatbot.core.penny.providers..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule pennyKbIsolation =
            noClasses().that().resideInAPackage("com.chatbot.core.penny.kb..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.chatbot.core.penny.rules..",
                            "com.chatbot.core.penny.escalation..",
                            "com.chatbot.core.penny.providers..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule pennyEscalationIsolation =
            noClasses().that().resideInAPackage("com.chatbot.core.penny.escalation..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.chatbot.core.penny.rules..",
                            "com.chatbot.core.penny.kb..",
                            "com.chatbot.core.penny.providers..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule pennyProvidersIsolation =
            noClasses().that().resideInAPackage("com.chatbot.core.penny.providers..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.chatbot.core.penny.rules..",
                            "com.chatbot.core.penny.kb..",
                            "com.chatbot.core.penny.escalation..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule paymentSubDomainIsolation =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.payment.transaction..")
                            .should().dependOnClassesThat()
                            .resideInAnyPackage(
                                    "com.chatbot.core.payment.invoice..",
                                    "com.chatbot.core.payment.gateway..",
                                    "com.chatbot.core.payment.merchant..",
                                    "com.chatbot.core.payment.plan..")
                            .allowEmptyShould(true);

    // Chiều ngược payment: plan/gateway/invoice chỉ được nói chuyện với transaction qua port + adapter.
    // Classes trong ..adapter.. được phép import transaction internals; phần còn lại bị cấm.
    @ArchTest
    static final ArchRule paymentSubDomainsUsePortsNotTransactionInternals =
            noClasses()
                    .that().resideInAnyPackage(
                                    "com.chatbot.core.payment.plan..",
                                    "com.chatbot.core.payment.gateway..",
                                    "com.chatbot.core.payment.invoice..")
                            .and().resideOutsideOfPackage("com.chatbot.core.payment.plan.adapter..")
                            .and().resideOutsideOfPackage("com.chatbot.core.payment.gateway.adapter..")
                            .and().resideOutsideOfPackage("com.chatbot.core.payment.invoice.adapter..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.chatbot.core.payment.transaction.model..",
                            "com.chatbot.core.payment.transaction.repository..",
                            "com.chatbot.core.payment.transaction.service..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule tenantSubDomainIsolation =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.tenant.profile..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.core.tenant.professional..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule webchatDomainIsolation =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.webchat..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("com.chatbot.spokes.webchat..")
                    .allowEmptyShould(true);

    // Kernel (TenantContext, guards, cache infra) phải độc lập với domain packages.
    // Domain -> kernel được phép; kernel -> domain bị cấm (tránh coupling ngược).
    @ArchTest
    static final ArchRule kernelIndependentOfCoreDomains =
            noClasses()
                    .that().resideInAPackage("com.chatbot.core.kernel..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.chatbot.core.address..",
                            "com.chatbot.core.ai..",
                            "com.chatbot.core.analytics..",
                            "com.chatbot.core.app..",
                            "com.chatbot.core.config..",
                            "com.chatbot.core.customer..",
                            "com.chatbot.core.identity..",
                            "com.chatbot.core.license..",
                            "com.chatbot.core.location..",
                            "com.chatbot.core.membership..",
                            "com.chatbot.core.message..",
                            "com.chatbot.core.notification..",
                            "com.chatbot.core.payment..",
                            "com.chatbot.core.penny..",
                            "com.chatbot.core.presence..",
                            "com.chatbot.core.routing..",
                            "com.chatbot.core.tenant..",
                            "com.chatbot.core.training..",
                            "com.chatbot.core.user..",
                            "com.chatbot.core.webchat..")
                    .allowEmptyShould(true);
}
