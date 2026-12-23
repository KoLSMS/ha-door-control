package info.kolsms.hadoorcontrol;

import java.net.URI;

/** Only direct HTTPS origins. Credentials are never represented in toString or errors. */
final class HaCredentials {
    final String origin;
    final String token;
    HaCredentials(String url, String token) {
        origin=normalizeOrigin(url);
        if(token==null || !token.matches("[A-Za-z0-9._~+/-]{30,4096}={0,2}"))
            throw new IllegalArgumentException("Invalid token format");
        this.token=token;
    }
    static String securityPage(String url){return normalizeOrigin(url)+"/profile/security";}
    static String normalizeOrigin(String url){
        try {
            URI u = new URI(url.trim());
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost()==null ||
                u.getRawUserInfo()!=null || u.getRawQuery()!=null || u.getRawFragment()!=null ||
                (u.getRawPath()!=null && !u.getRawPath().isEmpty() && !"/".equals(u.getRawPath())) ||
                u.getPort()>65535 || u.getPort()==0) throw new IllegalArgumentException();
            return "https://"+u.getRawAuthority();
        } catch(Exception e) { throw new IllegalArgumentException("Invalid HTTPS origin"); }
    }
}
