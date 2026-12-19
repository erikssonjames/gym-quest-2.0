package com.heroweight.platform;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Events between modules are handled by {@code @ApplicationModuleListener} methods: after the
 * publishing transaction has committed, on another thread, in a transaction of their own. The event
 * is stored in {@code event_publication} until its listener has finished.
 */
@Configuration
@EnableAsync
class EventsConfig {}
