package com.zerovisual.util;

/** The relay address; -Dzerovisual.relay points a test build at a local one. */
public final class Relay {
	public static final String URL = System.getProperty("zerovisual.relay", "wss://zerovisual-relay.zerovisual.workers.dev");

	private Relay() {
	}
}
