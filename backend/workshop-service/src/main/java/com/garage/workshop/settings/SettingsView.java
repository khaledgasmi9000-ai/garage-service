package com.garage.workshop.settings;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

record SettingsView(
		@NotBlank(message = "Enter the shop name.") @Size(max = 120, message = "The shop name is too long.") String shopName,
		@NotNull(message = "Enter the address.") @Size(max = 255, message = "The address is too long.") String address,
		@NotNull(message = "Enter the phone number.") @Size(max = 30, message = "The phone number is too long.") String phone,
		@NotNull(message = "Enter the currency.") @Pattern(regexp = "[A-Z]{3}", message = "The currency is a code of three letters, such as TND.") String currency,
		@NotNull(message = "Enter the tax rate.") @PositiveOrZero(message = "The tax rate cannot be negative.") @DecimalMax(value = "100", message = "The tax rate cannot be above 100.") @Digits(integer = 3, fraction = 2, message = "The tax rate has two decimals at most.") BigDecimal taxRate,
		@NotNull(message = "Enter the labor rate.") @PositiveOrZero(message = "The labor rate cannot be negative.") @Digits(integer = 9, fraction = 3, message = "The labor rate has three decimals at most.") BigDecimal laborRate) {
}
