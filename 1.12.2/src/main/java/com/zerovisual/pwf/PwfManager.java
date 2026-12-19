package com.zerovisual.pwf;

import java.util.ArrayList;
import java.util.List;

public final class PwfManager {
	private static final List<PwfSession> hosted = new ArrayList<>();
	private static PwfSession joining;
	private static final long ROOM = new java.security.SecureRandom().nextLong();

	private PwfManager() {
	}

	private static volatile int lanPort;

	public static void setLanPort(int port) {
		lanPort = port;
	}

	public static int lanPort() {
		return lanPort;
	}

	public static synchronized PwfSession currentHost(int lanPort) {
		if (hosted.isEmpty()) hosted.add(PwfSession.host(lanPort, ROOM));
		return hosted.get(hosted.size() - 1);
	}

	public static synchronized PwfSession newHost(int lanPort) {
		PwfSession s = PwfSession.host(lanPort, ROOM);
		hosted.add(s);
		return s;
	}

	public static synchronized int connectedFriends() {
		int n = 0;
		for (PwfSession s : hosted) if (s.state() == PwfSession.State.CONNECTED) n++;
		return n;
	}

	public static synchronized void setJoining(PwfSession session) {
		if (joining != null && joining != session) joining.close();
		joining = session;
	}

	public static synchronized PwfSession joining() {
		return joining;
	}

	public static synchronized String room() {
		if (!hosted.isEmpty()) return Long.toHexString(ROOM);
		if (joining != null && joining.state() == PwfSession.State.CONNECTED) return Long.toHexString(joining.room());
		return null;
	}

	public static synchronized void closeHosted() {
		for (PwfSession s : hosted) s.close();
		hosted.clear();
	}
}
