package com.shipshare.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class BookingFormDto {

    @NotNull(message = "Please enter the space (CBM) you want to book")
    @DecimalMin(value = "0.01", message = "Requested CBM must be at least 0.01")
    @Digits(integer = 4, fraction = 2, message = "Requested CBM must have up to 4 digits and 2 decimal places")
    private BigDecimal requestedCbm;
}
