/**
 * Who follows whom, who may see whom, the feed with its reactions and comments, and what players
 * report about each other. The feed is put together when it is read; a milestone gets onto it by
 * an event of the module that owns it, and a session only when its player shares it. Other modules
 * hear of what players do to each other through the events in this package.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Social")
package com.heroweight.social;
