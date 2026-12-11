package com.flighttracker.provider;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import com.flighttracker.airport.AirportService;
import com.flighttracker.config.AppProperties;

/** Chooses the active price provider from {@code flighttracker.price-provider}. */
@Configuration
public class ProviderConfig {

    @Bean
    public FlightPriceProvider flightPriceProvider(AppProperties props, AirportService airports) {
        if (TravelpayoutsPriceProvider.NAME.equalsIgnoreCase(props.priceProvider())) {
            return new TravelpayoutsPriceProvider(RestClient.builder(), props);
        }
        return new SimulatedPriceProvider(airports, props.currency());
    }
}
