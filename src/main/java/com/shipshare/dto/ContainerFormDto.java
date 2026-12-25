package com.shipshare.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
public class ContainerFormDto {

    @NotBlank(message = "Origin is required")
    @Size(max = 100, message = "Origin must be 100 characters or fewer")
    private String origin;

    @NotBlank(message = "Destination is required")
    @Size(max = 100, message = "Destination must be 100 characters or fewer")
    private String destination;

    @NotNull(message = "Departure date is required")
    @FutureOrPresent(message = "Departure date must be today or in the future")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate departureDate;

    @NotBlank(message = "Container type is required")
    @Pattern(regexp = "20FT|40FT|40HC", message = "Container type must be 20FT, 40FT, or 40HC")
    private String containerType;

    @NotNull(message = "Total capacity (CBM) is required")
    @DecimalMin(value = "0.1", message = "Total capacity must be at least 0.1 CBM")
    @Digits(integer = 4, fraction = 2, message = "Total capacity must have up to 4 digits and 2 decimal places")
    private BigDecimal totalCapacityCbm;

    @NotNull(message = "Price per CBM is required")
    @DecimalMin(value = "0.01", message = "Price per CBM must be at least 0.01")
    @Digits(integer = 8, fraction = 2, message = "Price per CBM must have up to 8 digits and 2 decimal places")
    private BigDecimal pricePerCbm;

    private boolean active = true;
}
