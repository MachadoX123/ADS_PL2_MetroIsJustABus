package com.metroisjustabus.ticketing.catalogue.api.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Set;
import java.util.regex.Pattern;

public record UpdateTicketTypeRequest(
        @Size(max = 255) String name,
        @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal price,
        Boolean available) {

    private static final Set<String> EDITABLE_FIELDS = Set.of("name", "price", "available");
    private static final Pattern DECIMAL = Pattern.compile("[0-9]{1,8}(\\.[0-9]{1,2})?");

    // Distinguish omitted fields from explicit nulls and avoid implicit JSON type coercion.
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static UpdateTicketTypeRequest fromJson(ObjectNode input) {
        if (input.isEmpty()) {
            throw new IllegalArgumentException("Supply at least one editable field");
        }
        var fields = input.fieldNames();
        while (fields.hasNext()) {
            if (!EDITABLE_FIELDS.contains(fields.next())) {
                throw new IllegalArgumentException("Unknown catalogue field");
            }
        }

        JsonNode name = input.get("name");
        JsonNode price = input.get("price");
        JsonNode available = input.get("available");
        if (name != null && (!name.isTextual() || name.textValue().isBlank())) {
            throw new IllegalArgumentException("name must be non-blank text");
        }
        if (price != null && (!price.isTextual() || !DECIMAL.matcher(price.textValue()).matches())) {
            throw new IllegalArgumentException("price must be a decimal string");
        }
        if (available != null && !available.isBoolean()) {
            throw new IllegalArgumentException("available must be a boolean");
        }
        return new UpdateTicketTypeRequest(
                name == null ? null : name.textValue().strip(),
                price == null ? null : new BigDecimal(price.textValue()).setScale(2),
                available == null ? null : available.booleanValue());
    }
}
