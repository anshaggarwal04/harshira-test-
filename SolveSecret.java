import java.io.*;
import java.math.BigInteger;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SolveSecret {
    // ----- exact rational -----
    static final class Frac {
        final BigInteger n, d; // always reduced, d>0
        Frac(BigInteger n, BigInteger d) {
            if (d.signum() == 0) throw new ArithmeticException("div by zero");
            if (d.signum() < 0) { n = n.negate(); d = d.negate(); }
            BigInteger g = n.signum() == 0 ? BigInteger.ONE : n.gcd(d);
            this.n = n.divide(g);
            this.d = d.divide(g);
        }
        static Frac of(BigInteger n) { return new Frac(n, BigInteger.ONE); }
        Frac add(Frac o){ return new Frac(this.n.multiply(o.d).add(o.n.multiply(this.d)), this.d.multiply(o.d)); }
        Frac mul(Frac o){ return new Frac(this.n.multiply(o.n), this.d.multiply(o.d)); }
        Frac div(Frac o){ return new Frac(this.n.multiply(o.d), this.d.multiply(o.n)); }
        boolean isInt(){ return d.equals(BigInteger.ONE); }
        @Override public boolean equals(Object o){
            if (!(o instanceof Frac)) return false;
            Frac f = (Frac)o; return this.n.equals(f.n) && this.d.equals(f.d);
        }
        @Override public int hashCode(){ return Objects.hash(n, d); }
        @Override public String toString(){ return isInt() ? n.toString() : (n + "/" + d); }
    }

    static class Share {
        BigInteger x, y;
        Share(BigInteger x, BigInteger y){ this.x = x; this.y = y; }
    }

    // parse a base-N number (2..36) to BigInteger
    static BigInteger parseBase(String s, int base){
        s = s.trim().toLowerCase();
        BigInteger B = BigInteger.valueOf(base);
        BigInteger v = BigInteger.ZERO;
        for (int i=0;i<s.length();i++){
            char c = s.charAt(i);
            int digit = (c>='0'&&c<='9') ? (c-'0') : (c>='a'&&c<='z' ? (10 + c - 'a') : -1);
            if (digit < 0 || digit >= base)
                throw new IllegalArgumentException("Bad digit '"+c+"' for base "+base);
            v = v.multiply(B).add(BigInteger.valueOf(digit));
        }
        return v;
    }

    // Lagrange interpolation at x=0 (returns f(0))
    static Frac lagrangeAtZero(List<Share> sub){
        Frac sum = Frac.of(BigInteger.ZERO);
        int k = sub.size();
        for (int i=0;i<k;i++){
            BigInteger xi = sub.get(i).x, yi = sub.get(i).y;
            BigInteger num = BigInteger.ONE, den = BigInteger.ONE;
            for (int j=0;j<k;j++){
                if (i==j) continue;
                BigInteger xj = sub.get(j).x;
                num = num.multiply(xj.negate());           // (0 - xj)
                den = den.multiply(xi.subtract(xj));       // (xi - xj)
            }
            Frac li0 = new Frac(num, den);
            sum = sum.add(li0.mul(Frac.of(yi)));
        }
        return sum;
    }

    // combinations generator (indices)
    static void comb(int n, int k, int start, int depth, int[] buf, List<int[]> out){
        if (depth==k){ out.add(buf.clone()); return; }
        for (int i=start; i<=n-(k-depth); i++){
            buf[depth]=i;
            comb(n,k,i+1,depth+1,buf,out);
        }
    }

    // score agreement by recomputing f(0) on each other point + (k-1) from the subset
    static Frac bestSecret(List<Share> shares, int k){
        int n = shares.size();
        List<int[]> subsets = new ArrayList<>();
        comb(n, k, 0, 0, new int[k], subsets);

        Frac bestVal = null;
        int bestAgree = -1;

        for (int[] idxs : subsets){
            List<Share> base = new ArrayList<>(k);
            for (int i : idxs) base.add(shares.get(i));

            Frac f0;
            try { f0 = lagrangeAtZero(base); }
            catch (Exception e){ continue; }

            int agree = 0;
            for (int p=0;p<n;p++){
                // build test set: this point + first (k-1) from base (ensure p is in)
                List<Share> test = new ArrayList<>(k);
                test.add(shares.get(p));
                int taken = 0;
                for (int i=0; i<base.size() && taken<k-1; i++){
                    if (base.get(i) == shares.get(p)) continue; // avoid duplicate ref
                    test.add(base.get(i));
                    taken++;
                }
                // If p was inside base and we skipped it, we still have k elements because taken will fill
                if (test.size() < k) { // need to pad from global list (rare)
                    for (int q=0; q<n && test.size()<k; q++){
                        Share cand = shares.get(q);
                        if (!test.contains(cand)) test.add(cand);
                    }
                }
                try {
                    Frac f0t = lagrangeAtZero(test);
                    if (f0t.equals(f0)) agree++;
                } catch (Exception ignored) {}
            }
            if (agree > bestAgree){
                bestAgree = agree;
                bestVal = f0;
            }
        }
        return bestVal;
    }

    // very small JSON extractor (regex-based for the given structure)
    static class ParsedInput {
        int n, k;
        List<Share> shares = new ArrayList<>();
    }

    static ParsedInput parseInput(String json){
        ParsedInput pi = new ParsedInput();

        // extract n and k
        Pattern pk = Pattern.compile("\"keys\"\\s*:\\s*\\{[^}]*?\"n\"\\s*:\\s*(\\d+)[^}]*?\"k\"\\s*:\\s*(\\d+)[^}]*?\\}", Pattern.DOTALL);
        Matcher mk = pk.matcher(json);
        if (!mk.find()) throw new RuntimeException("Cannot find keys.n/k");
        pi.n = Integer.parseInt(mk.group(1));
        pi.k = Integer.parseInt(mk.group(2));

        // extract shares:  "<x>": { "base": "<b>", "value": "<val>" }
        Pattern ps = Pattern.compile("\"(\\d+)\"\\s*:\\s*\\{\\s*\"base\"\\s*:\\s*\"(\\d+)\"\\s*,\\s*\"value\"\\s*:\\s*\"([0-9A-Za-z]+)\"\\s*\\}", Pattern.DOTALL);
        Matcher ms = ps.matcher(json);
        while (ms.find()){
            BigInteger x = new BigInteger(ms.group(1));
            int base = Integer.parseInt(ms.group(2));
            String val = ms.group(3);
            BigInteger y = parseBase(val, base);
            pi.shares.add(new Share(x, y));
        }

        if (pi.shares.size() < pi.k)
            throw new RuntimeException("Not enough shares: have "+pi.shares.size()+", need k="+pi.k);
        return pi;
    }

    public static void main(String[] args) throws Exception {
        // Read all stdin
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(System.in))){
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        }
        String json = sb.toString();

        ParsedInput pi = parseInput(json);

        Frac secret = bestSecret(pi.shares, pi.k);
        if (secret == null) {
            System.out.println("Failed");
            return;
        }
        System.out.println(secret.toString());
    }
}