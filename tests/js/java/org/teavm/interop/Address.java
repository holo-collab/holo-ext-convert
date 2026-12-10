package org.teavm.interop;
public final class Address {
    public byte[] data;
    private Address(byte[] data) { this.data = data; }
    public static Address ofData(byte[] data) { return new Address(data); }
}
