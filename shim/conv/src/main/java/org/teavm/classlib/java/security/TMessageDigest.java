package org.teavm.classlib.java.security;

import probe.crypto.Digest;

/** java.security.MessageDigest for the module: MD5, SHA-1, SHA-224, SHA-256, SHA-384, SHA-512 in plain code (probe.crypto). */
public class TMessageDigest {
    private final Digest d;
    private final String alg;

    private TMessageDigest(Digest d, String alg) {
        this.d = d;
        this.alg = alg;
    }

    public static TMessageDigest getInstance(String algorithm) throws java.security.NoSuchAlgorithmException {
        Digest d = algorithm == null ? null : Digest.forName(algorithm);
        if (d == null) throw new java.security.NoSuchAlgorithmException(algorithm + " MessageDigest not available");
        return new TMessageDigest(d, algorithm);
    }

    public static TMessageDigest getInstance(String algorithm, String provider) throws java.security.NoSuchAlgorithmException {
        return getInstance(algorithm);
    }

    public final String getAlgorithm() { return alg; }
    public final int getDigestLength() { return d.length(); }
    public void update(byte b) { d.update(b); }
    public void update(byte[] in) { d.update(in, 0, in.length); }
    public void update(byte[] in, int off, int len) { d.update(in, off, len); }

    public final void update(java.nio.ByteBuffer buf) {
        byte[] t = new byte[buf.remaining()];
        buf.get(t);
        d.update(t, 0, t.length);
    }

    public byte[] digest() { return d.digest(); }

    public byte[] digest(byte[] in) {
        d.update(in, 0, in.length);
        return d.digest();
    }

    public int digest(byte[] out, int off, int len) throws java.security.DigestException {
        if (len < d.length()) throw new java.security.DigestException("Length must be at least " + d.length() + " for " + alg + "digests");
        byte[] r = d.digest();
        System.arraycopy(r, 0, out, off, r.length);
        return r.length;
    }

    public void reset() { d.reset(); }

    public static boolean isEqual(byte[] a, byte[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        int x = 0;
        for (int i = 0; i < a.length; i++) x |= a[i] ^ b[i];
        return x == 0;
    }

    @Override public String toString() { return alg + " Message Digest"; }
}
