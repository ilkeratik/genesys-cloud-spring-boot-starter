package com.ilkeratik.genesys.sample.infrastructure.crm;

import com.ilkeratik.genesys.sample.domain.model.CrmCustomer;
import com.ilkeratik.genesys.sample.domain.model.CrmNote;
import com.ilkeratik.genesys.sample.domain.port.ExternalCrmPort;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.context.annotation.Fallback;
import org.springframework.stereotype.Component;

/**
 * In-memory sandbox {@link ExternalCrmPort} adapter used when no real CRM adapter bean is supplied.
 */
@Component
@Fallback
public class SandboxExternalCrmAdapter implements ExternalCrmPort {

    private static final List<CrmCustomer> CUSTOMERS = List.of(
            new CrmCustomer(
                    "CRM-10482",
                    "Sofia",
                    "Mendes",
                    "Head of Operations",
                    "Acme Enterprise EU",
                    "sofia.mendes@acme-enterprise.eu",
                    "+351 21 049 8821",
                    "Platinum",
                    "PT",
                    "AC-8821",
                    "voice",
                    "Verified",
                    "MFA / App Token",
                    "2026-12-29T09:42:00Z"
            ),
            new CrmCustomer(
                    "CRM-20915",
                    "Marcus",
                    "Chen",
                    "VP Finance",
                    "NordicPay FinTech",
                    "marcus.chen@nordicpay.io",
                    "+44 20 7946 0912",
                    "Gold",
                    "UK",
                    "NP-4410",
                    "chat",
                    "Verified",
                    "Voice Biometrics",
                    "2026-12-27T14:20:00Z"
            ),
            new CrmCustomer(
                    "CRM-31840",
                    "Elena",
                    "Petrova",
                    "Operations Manager",
                    "VivaLoja Retail",
                    "elena.petrova@vivaloja.eu",
                    "+31 20 794 0183",
                    "Standard",
                    "NL",
                    "VL-2089",
                    "email",
                    "Unverified",
                    "Pending",
                    "2026-12-26T09:15:00Z"
            ),
            new CrmCustomer(
                    "CRM-42507",
                    "David",
                    "Alvarez",
                    "IT Director",
                    "MedIberia Health",
                    "david.alvarez@mediberia.es",
                    "+34 91 555 0194",
                    "Gold",
                    "ES",
                    "MI-3102",
                    "message",
                    "Partial",
                    "SMS OTP",
                    "2026-12-23T16:10:00Z"
            )
    );

    private static final Map<String, List<CrmNote>> NOTES = Map.of(
            "CRM-10482", List.of(
                    new CrmNote(
                            "crm-n-1",
                            "CRM-10482",
                            "Approved annual SEPA limit upgrade; prefers direct callback before 16:00 WET.",
                            "Sofia Martins",
                            "2026-12-28T11:22:00Z"
                    ),
                    new CrmNote(
                            "crm-n-2",
                            "CRM-10482",
                            "Multi-region SSO migration completed smoothly — keep VIP routing flag enabled.",
                            "Ilker Atik",
                            "2026-12-12T16:05:00Z"
                    )
            ),
            "CRM-20915", List.of(
                    new CrmNote(
                            "crm-n-3",
                            "CRM-20915",
                            "Quarterly PCI attestation requested via secure portal; voice biometrics enrolled.",
                            "Lucas Ferreira",
                            "2026-12-20T09:30:00Z"
                    )
            ),
            "CRM-31840", List.of(
                    new CrmNote(
                            "crm-n-4",
                            "CRM-31840",
                            "Complete identity verification before disclosing billing or order changes.",
                            "Sofia Martins",
                            "2026-12-18T14:05:00Z"
                    )
            ),
            "CRM-42507", List.of(
                    new CrmNote(
                            "crm-n-5",
                            "CRM-42507",
                            "Partial SMS OTP verification active; escalate high-value changes to Tier 2.",
                            "Lucas Ferreira",
                            "2026-12-22T10:12:00Z"
                    )
            )
    );

    @Override
    public List<CrmCustomer> searchCustomers(String query) {
        if (query == null || query.isBlank()) {
            return CUSTOMERS;
        }
        String needle = query.trim().toLowerCase(Locale.ROOT);
        return CUSTOMERS.stream()
                .filter(c -> matches(c, needle))
                .toList();
    }

    @Override
    public Optional<CrmCustomer> findByCrmId(String crmId) {
        if (crmId == null || crmId.isBlank()) {
            return Optional.empty();
        }
        String target = crmId.trim();
        return CUSTOMERS.stream()
                .filter(c -> c.crmId().equalsIgnoreCase(target))
                .findFirst();
    }

    @Override
    public List<CrmNote> findNotesByCrmId(String crmId) {
        if (crmId == null || crmId.isBlank()) {
            return List.of();
        }
        return NOTES.entrySet().stream()
                .filter(e -> e.getKey().equalsIgnoreCase(crmId.trim()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(List.of());
    }

    private boolean matches(CrmCustomer c, String needle) {
        String fullName = (c.firstName() + " " + c.lastName()).toLowerCase(Locale.ROOT);
        return c.crmId().toLowerCase(Locale.ROOT).contains(needle)
                || fullName.contains(needle)
                || c.organization().toLowerCase(Locale.ROOT).contains(needle)
                || c.email().toLowerCase(Locale.ROOT).contains(needle)
                || c.accountCode().toLowerCase(Locale.ROOT).contains(needle);
    }
}
