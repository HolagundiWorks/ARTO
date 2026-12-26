package local.dashboard;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/**
 * One request to ARTO on the office PC over the office network, inside TLS. The server is known by the fingerprint of its certificate,
 * which the user has compared once; nothing is sent to a server with any other.
 */
final class EstiLink {
    static final int PORT=47510; private static final int MESSAGE=1<<20, FILE=64<<20;
    /** Its message is written for the user. */
    static final class Refused extends IOException { Refused(String message) { super(message); } }
    private final String host; private final int port; private final String fingerprint; private String token="";
    EstiLink(String host,int port,String fingerprint) { this.host=host; this.port=port; this.fingerprint=fingerprint; }

    /** The fingerprint of the server at this address, sending it nothing. */
    static String fingerprint(String host,int port) throws IOException { String[] seen={""}; try(SSLSocket socket=open(host,port,found->{ seen[0]=found; return true; })) { return seen[0]; } }

    void signIn(String user,String password) throws IOException { token=""; try { token=ask(new JSONObject().put("Command","signin").put("User",user).put("Password",password),null).getString("Token"); } catch(JSONException odd) { throw new IOException(odd); } }
    boolean signedIn() { return !token.isEmpty(); }
    void forget() { token=""; }

    /** What it answers with. */
    byte[] send(String command,byte[] file) throws IOException { byte[][] got={null}; try { ask(new JSONObject().put("Command",command),file,got); } catch(JSONException odd) { throw new IOException(odd); } return got[0]; }

    private JSONObject ask(JSONObject request,byte[] file,byte[][]... into) throws IOException, JSONException {
        for(String field:new String[]{"User","Password","Name"}) if(!request.has(field)) request.put(field,""); request.put("Token",token); byte[] text=request.toString().getBytes(StandardCharsets.UTF_8);
        try(SSLSocket socket=open(host,port,fingerprint::equals)) {
            DataOutputStream out=new DataOutputStream(new java.io.BufferedOutputStream(socket.getOutputStream())); out.writeInt(text.length); out.writeInt(file==null?0:file.length); out.write(text); if(file!=null) out.write(file); out.flush();
            DataInputStream in=new DataInputStream(new java.io.BufferedInputStream(socket.getInputStream())); int length=in.readInt(),more=in.readInt(); if(length<=0 || length>MESSAGE || more<0 || more>FILE) throw new IOException("Not Esti");
            byte[] said=new byte[length]; in.readFully(said); JSONObject reply=new JSONObject(new String(said,StandardCharsets.UTF_8)); String error=reply.optString("Error"); if(!error.isEmpty() && !reply.isNull("Error")) throw new Refused(error);
            byte[] body=new byte[more]; in.readFully(body); if(into.length>0) into[0][0]=body; return reply;
        }
    }

    private interface Known { boolean is(String fingerprint); }
    private static SSLSocket open(String host,int port,Known known) throws IOException {
        boolean[] other={false};
        // The office's own certificate: no authority vouches for it, only the fingerprint does.
        X509TrustManager trust=new X509TrustManager() {
            @Override public void checkClientTrusted(X509Certificate[] chain,String type) throws CertificateException { throw new CertificateException(); }
            @Override public void checkServerTrusted(X509Certificate[] chain,String type) throws CertificateException { if(!known.is(print(chain[0]))) { other[0]=true; throw new CertificateException("Another server"); } }
            @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
        };
        Socket plain=new Socket();
        try {
            SSLContext context=SSLContext.getInstance("TLS"); context.init(null,new TrustManager[]{trust},null); plain.connect(new InetSocketAddress(host,port),6000); plain.setSoTimeout(30000);
            SSLSocket socket=(SSLSocket)context.getSocketFactory().createSocket(plain,host,port,true); socket.startHandshake(); return socket;
        } catch(GeneralSecurityException odd) { plain.close(); throw new IOException(odd); }
        catch(IOException error) { plain.close(); if(other[0]) throw new Refused("This is not the office server you confirmed. Compare its fingerprint again in ARTO on the office PC."); if(error instanceof SSLException) throw error; throw new Refused("No answer from the office. ARTO must be open there with Network sharing on, and the phone on the office Wi-Fi."); }
    }
    /** As ARTO shows it: groups of four. */
    static String print(X509Certificate certificate) throws CertificateException {
        try { byte[] sum=MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded()); StringBuilder all=new StringBuilder(); for(int i=0;i<sum.length;i++) { if(i>0 && i%2==0) all.append(' '); all.append(String.format("%02X",sum[i])); } return all.toString(); }
        catch(java.security.NoSuchAlgorithmException impossible) { throw new CertificateException(impossible); }
    }
}
