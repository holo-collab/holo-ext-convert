package org.teavm.classlib.java.net;

/** There is no name lookup inside the module (the app resolves names): lookups fail. */
public class TInetAddress implements java.io.Serializable {
    private final String host;
    private final byte[] addr;

    private TInetAddress(String host, byte[] addr) {
        this.host = host;
        this.addr = addr;
    }

    public static java.net.InetAddress getByName(String host) throws java.net.UnknownHostException {
        throw new java.net.UnknownHostException(host + ": name lookup is done by the app");
    }

    public static java.net.InetAddress[] getAllByName(String host) throws java.net.UnknownHostException {
        throw new java.net.UnknownHostException(host + ": name lookup is done by the app");
    }

    public static java.net.InetAddress getByAddress(byte[] addr) throws java.net.UnknownHostException {
        throw new java.net.UnknownHostException("no addresses in the module");
    }

    public String getHostName() { return host; }
    public String getHostAddress() { return host; }
    public byte[] getAddress() { return addr.clone(); }
}
