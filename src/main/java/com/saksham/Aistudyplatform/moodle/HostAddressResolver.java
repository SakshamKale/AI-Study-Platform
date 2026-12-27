package com.saksham.Aistudyplatform.moodle;

import java.net.InetAddress;
import java.net.UnknownHostException;

public interface HostAddressResolver {

    InetAddress[] resolve(String host) throws UnknownHostException;
}
