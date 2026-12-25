package com.shipshare.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@AllArgsConstructor
@Builder
public class ContainerDetailsDto {

    private Long id;
    private String origin;
    private String destination;
    private LocalDate departureDate;
    private String containerType;
    private BigDecimal totalCapacityCbm;
    private BigDecimal availableCapacityCbm;
    private BigDecimal pricePerCbm;
    private String providerCompanyName;
    private String providerName;
}
