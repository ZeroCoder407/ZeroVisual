package com.zerovisual.pwf;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

public final class InviteCode {
	final boolean answer;
	final long session;
	final byte[] secret;
	final List<InetSocketAddress> addresses;
	final NetInfo net;
	final long room;

	public InviteCode(boolean answer, long session, byte[] secret, List<InetSocketAddress> addresses, NetInfo net, long room) {
		this.answer = answer;
		this.session = session;
		this.secret = secret;
		this.addresses = addresses;
		this.net = net;
		this.room = room;
	}

	public boolean answer() {
		return answer;
	}

	public long session() {
		return session;
	}

	public byte[] secret() {
		return secret;
	}

	public List<InetSocketAddress> addresses() {
		return addresses;
	}

	public NetInfo net() {
		return net;
	}

	public long room() {
		return room;
	}

	private static final String INVITE_PREFIX = "ZV-INV-";
	private static final String ANSWER_PREFIX = "ZV-ANS-";
	private static final int VERSION = 2;

	public static final class NetInfo {
		final int publicIndex;
		final boolean symmetric;
		final int portDelta;
		final boolean upnp;
		final boolean cgnat;
		final boolean vpn;

		public NetInfo(int publicIndex, boolean symmetric, int portDelta, boolean upnp, boolean cgnat, boolean vpn) {
			this.publicIndex = publicIndex;
			this.symmetric = symmetric;
			this.portDelta = portDelta;
			this.upnp = upnp;
			this.cgnat = cgnat;
			this.vpn = vpn;
		}

		public int publicIndex() {
			return publicIndex;
		}

		public boolean symmetric() {
			return symmetric;
		}

		public int portDelta() {
			return portDelta;
		}

		public boolean upnp() {
			return upnp;
		}

		public boolean cgnat() {
			return cgnat;
		}

		public boolean vpn() {
			return vpn;
		}

		public static final NetInfo UNKNOWN = new NetInfo(-1, false, 0, false, false, false);
	}

	public String encode() {
		try {
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			DataOutputStream out = new DataOutputStream(bytes);
			out.writeByte(VERSION);
			out.writeLong(session);

			if (!answer) out.write(secret);
			out.writeByte(addresses.size());
			for (InetSocketAddress a : addresses) {
				byte[] ip = a.getAddress().getAddress();
				out.writeByte(ip.length);
				out.write(ip);
				out.writeShort(a.getPort());
			}
			out.writeByte(net.publicIndex());
			out.writeByte((net.symmetric() ? 1 : 0) | (net.upnp() ? 2 : 0) | (net.cgnat() ? 4 : 0) | (net.vpn() ? 8 : 0));
			out.writeShort(Math.max(-32768, Math.min(32767, net.portDelta())));

			out.writeLong(room);
			return (answer ? ANSWER_PREFIX : INVITE_PREFIX) + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	public static InviteCode decode(String text, boolean answer) {
		if (text == null) return null;
		String code = text.replaceAll("\\s", "");
		String prefix = answer ? ANSWER_PREFIX : INVITE_PREFIX;
		if (!code.startsWith(prefix)) return null;
		try {
			DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(Base64.getUrlDecoder().decode(code.substring(prefix.length()))));
			if (in.readUnsignedByte() != VERSION) return null;
			long session = in.readLong();
			byte[] secret = new byte[16];
			if (!answer) in.readFully(secret);
			int count = in.readUnsignedByte();
			List<InetSocketAddress> addresses = new ArrayList<>();
			for (int i = 0; i < count && i < 32; i++) {
				int len = in.readUnsignedByte();
				if (len != 4 && len != 16) return null;
				byte[] ip = new byte[len];
				in.readFully(ip);
				addresses.add(new InetSocketAddress(InetAddress.getByAddress(ip), in.readUnsignedShort()));
			}
			int publicIndex = in.readByte();
			int flags = in.readUnsignedByte();
			int delta = in.readShort();
			NetInfo net = new NetInfo(publicIndex < addresses.size() ? publicIndex : -1, (flags & 1) != 0, delta, (flags & 2) != 0, (flags & 4) != 0, (flags & 8) != 0);
			long room = in.available() >= 8 ? in.readLong() : 0;
			return new InviteCode(answer, session, answer ? null : secret, addresses, net, room);
		} catch (IOException | IllegalArgumentException e) {
			return null;
		}
	}
}
