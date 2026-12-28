package com.saksham.Aistudyplatform.moodle;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.saksham.Aistudyplatform.exception.InvalidMoodleConnectionException;

@Component
public class MoodleUrlValidator {

    private final HostAddressResolver hostAddressResolver;

    public MoodleUrlValidator(HostAddressResolver hostAddressResolver) {
        this.hostAddressResolver = hostAddressResolver;
    }

    public String validateDownloadUrl(String siteUrl, String fileUrl) {
        String normalizedSite = validateAndNormalize(siteUrl);
        if (fileUrl == null || fileUrl.isBlank()) {
            throw new InvalidMoodleConnectionException("Moodle file URL is missing");
        }
        URI fileUri;
        try {
            fileUri = URI.create(fileUrl.trim().replace(" ", "%20"));
        } catch (IllegalArgumentException exception) {
            throw new InvalidMoodleConnectionException("Moodle file URL is not valid");
        }
        if (!"https".equalsIgnoreCase(fileUri.getScheme())) {
            throw new InvalidMoodleConnectionException("Moodle file URL must use HTTPS");
        }
        if (fileUri.getUserInfo() != null) {
            throw new InvalidMoodleConnectionException("Moodle file URL must not include a username or password");
        }
        String siteHost = URI.create(normalizedSite).getHost();
        if (fileUri.getHost() == null || !siteHost.equalsIgnoreCase(fileUri.getHost())) {
            throw new InvalidMoodleConnectionException("Moodle file URL must stay on the connected Moodle host");
        }
        String path = fileUri.getPath() == null ? "" : fileUri.getPath();
        if (!path.contains("/pluginfile.php/")) {
            throw new InvalidMoodleConnectionException("Moodle file URL is not a downloadable course file");
        }
        rejectPrivateAddresses(fileUri.getHost().toLowerCase(Locale.ROOT));
        int port = fileUri.getPort();
        String authority = port == -1 ? fileUri.getHost().toLowerCase(Locale.ROOT) : fileUri.getHost().toLowerCase(Locale.ROOT) + ":" + port;
        String rawPath = fileUri.getRawPath();
        if (rawPath == null || rawPath.isBlank()) {
            rawPath = path;
        }
        return "https://" + authority + rawPath;
    }

    public String validateAndNormalize(String siteUrl) {
        if (siteUrl == null || siteUrl.isBlank()) {
            throw new InvalidMoodleConnectionException("A Moodle site URL is required");
        }

        URI uri;
        try {
            uri = URI.create(siteUrl.trim());
        } catch (IllegalArgumentException exception) {
            throw new InvalidMoodleConnectionException("Enter a valid Moodle site URL");
        }

        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            throw new InvalidMoodleConnectionException("Moodle site URL must use HTTPS");
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new InvalidMoodleConnectionException("Moodle site URL must include a host name");
        }
        if (uri.getUserInfo() != null) {
            throw new InvalidMoodleConnectionException("Moodle site URL must not include a username or password");
        }
        if (uri.getQuery() != null || uri.getFragment() != null) {
            throw new InvalidMoodleConnectionException("Moodle site URL must not include a query or token");
        }

        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if ("localhost".equals(host) || host.endsWith(".localhost")) {
            throw new InvalidMoodleConnectionException("Moodle site URL must be a public HTTPS address");
        }

        rejectPrivateAddresses(host);

        String path = uri.getPath() == null ? "" : uri.getPath();
        if (path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        int port = uri.getPort();
        String authority = port == -1 ? host : host + ":" + port;
        return "https://" + authority + path;
    }

    private void rejectPrivateAddresses(String host) {
        InetAddress[] addresses;
        try {
            addresses = hostAddressResolver.resolve(host);
        } catch (UnknownHostException exception) {
            throw new InvalidMoodleConnectionException("Moodle site host could not be resolved");
        }
        if (addresses == null || addresses.length == 0) {
            throw new InvalidMoodleConnectionException("Moodle site host could not be resolved");
        }
        for (InetAddress address : addresses) {
            if (!isPublicAddress(address)) {
                throw new InvalidMoodleConnectionException("Moodle site URL must be a public HTTPS address");
            }
        }
    }

    static boolean isPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return false;
        }

        byte[] bytes = address.getAddress();
        if (bytes.length == 4) {
            return isPublicIpv4(bytes);
        }
        if (bytes.length == 16) {
            if (isIpv4Mapped(bytes)) {
                return isPublicIpv4(new byte[] {bytes[12], bytes[13], bytes[14], bytes[15]});
            }
            int first = bytes[0] & 0xff;
            return (first & 0xfe) != 0xfc;
        }
        return false;
    }

    private static boolean isIpv4Mapped(byte[] bytes) {
        for (int index = 0; index < 10; index++) {
            if (bytes[index] != 0) {
                return false;
            }
        }
        return bytes[10] == (byte) 0xff && bytes[11] == (byte) 0xff;
    }

    private static boolean isPublicIpv4(byte[] bytes) {
        int first = bytes[0] & 0xff;
        int second = bytes[1] & 0xff;
        if (first == 0 || first == 10 || first == 127 || first >= 224) {
            return false;
        }
        if (first == 100 && second >= 64 && second <= 127) {
            return false;
        }
        if (first == 169 && second == 254) {
            return false;
        }
        if (first == 172 && second >= 16 && second <= 31) {
            return false;
        }
        if (first == 192 && second == 168) {
            return false;
        }
        if (first == 192 && second == 0 && (bytes[2] & 0xff) == 0) {
            return false;
        }
        if (first == 198 && (second == 18 || second == 19)) {
            return false;
        }
        return true;
    }
}
