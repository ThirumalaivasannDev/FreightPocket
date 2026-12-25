package com.shipshare.dto;

import com.shipshare.enums.BookingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
@Builder
public class BookingViewDto {

    private Long id;
    private Long containerId;
    private String origin;
    private String destination;
    private LocalDate departureDate;
    private String containerType;
    private BigDecimal requestedCbm;
    private BigDecimal totalPrice;
    private BookingStatus status;
    private LocalDateTime createdAt;

    // Provider details for exporter's list; exporter details for provider's list.
    private String counterpartyName;
    private String counterpartyCompany;

    // Deliberate decision: populated ONLY in the provider's view so the provider can contact the exporter.
    private String exporterEmail;

    // Action flags keep business-state logic out of Thymeleaf templates.
    private boolean canCancel;
    private boolean canConfirm;
    private boolean canReject;
}
