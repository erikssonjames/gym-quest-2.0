/**
 * How the service itself is doing: the data health checks, how the scheduled jobs last fared, the
 * events still waiting to be handled, and the numbers the alerts are made of. It reads the tables
 * of every module and writes to none of them. No module depends on it.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Operations")
package com.heroweight.operations;
