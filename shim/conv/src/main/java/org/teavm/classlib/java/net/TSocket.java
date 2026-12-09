package org.teavm.classlib.java.net;

/** Names only (see TServerSocket): there is never a connected socket in a module. */
public class TSocket implements java.io.Closeable {
    private boolean closed;

    public TSocket() {}

    public java.io.InputStream getInputStream() throws java.io.IOException { throw new java.io.IOException("a module has no sockets"); }
    public java.io.OutputStream getOutputStream() throws java.io.IOException { throw new java.io.IOException("a module has no sockets"); }
    public java.net.InetAddress getInetAddress() { return null; }
    public void setSoTimeout(int ms) {}
    public void setTcpNoDelay(boolean on) {}
    public void setKeepAlive(boolean on) {}
    public void shutdownInput() {}
    public void shutdownOutput() {}
    public boolean isClosed() { return closed; }
    public boolean isConnected() { return false; }
    @Override public void close() { closed = true; }
}
