package com.vhvedchenya.priceservice.config;

import com.vhvedchenya.priceservice.scheduler.price.PricePollingScheduler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import java.time.Duration;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(prefix = "binance.polling", name = "enabled", matchIfMissing = true)
public class BinanceSchedulingConfiguration implements SchedulingConfigurer {

    private final PricePollingScheduler scheduler;
    private final Duration pollInterval;

    public BinanceSchedulingConfiguration(
            PricePollingScheduler scheduler,
            @Value("${BINANCE_POLL_INTERVAL:PT30S}") String pollInterval
    ) {
        this.scheduler = scheduler;
        this.pollInterval = Duration.parse(pollInterval);
        if (this.pollInterval.isZero() || this.pollInterval.isNegative()) {
            throw new IllegalArgumentException("BINANCE_POLL_INTERVAL must be a positive duration");
        }
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addFixedDelayTask(scheduler::poll, pollInterval);
    }
}
