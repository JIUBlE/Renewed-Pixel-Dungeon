import com.android.apksig.ApkVerifier;
import java.io.File;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.HexFormat;
import java.util.List;

/** Verify complete APK signature and require exactly the owner's pinned signer. */
public class VerifyApk {
    public static void main(String[] args) throws Exception {
        if (args.length != 2 || !args[1].matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("APK path and lowercase SHA-256 pin required.");
        }
        ApkVerifier.Result result = new ApkVerifier.Builder(new File(args[0])).build().verify();
        if (!result.isVerified()) {
            System.err.println("APK signature verification failed: " + result.getErrors());
            System.exit(1);
        }
        List<X509Certificate> signers = result.getSignerCertificates();
        if (signers.size() != 1) {
            throw new IllegalStateException("Expected exactly one APK signer; found " + signers.size());
        }
        String actual = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(signers.get(0).getEncoded()));
        if (!actual.equals(args[1])) {
            throw new IllegalStateException("APK signer certificate does not match the pinned INDEV certificate.");
        }
        System.out.println(actual);
    }
}
