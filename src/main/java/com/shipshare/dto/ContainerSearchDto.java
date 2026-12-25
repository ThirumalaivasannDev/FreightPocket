package com.shipshare.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
public class ContainerSearchDto {

    private String origin;

    private String destination;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate departureFrom;

    @DecimalMin(value = "0.01", message = "Required CBM must be at least 0.01")
    @Digits(integer = 4, fraction = 2, message = "Required CBM must have up to 4 digits and 2 decimal places")
    private BigDecimal requiredCbm;

    private String sortBy = "departureDate";

    private String direction = "asc";

    private int page = 0;
}
