import java.util.*;
import tlc2.util.FP64;
import tlc2.value.*;
import tlc2.value.impl.*;
import util.UniqueString;
/**
 * Fingerprints of random values, asked again and again with random fingerprints before, for all polynomials that TLC has: against TLC's own way, byte by byte, which is written down here once more. The second time that a value is asked, it multiplies and adds, see `stla.spec.Stamp`.
 * `java -cp CLASSES:tla2tools.jar Stamps SEED ROUNDS libmachine.so`. Without the library there is no instruction for that, and all values go TLC's way.
 */
public class Stamps {
  static long mod[]=new long[256]; static void init(long poly){ long[] pw=new long[72]; long t=0x8000000000000000L; for(int i=0;i<72;i++){ pw[i]=t; t=(t>>>1)^((t&1)!=0?poly:0);} for(int j=0;j<256;j++){ long v=0; for(int k=0;k<8;k++) if((j&(1<<k))!=0) v^=pw[71-k]; mod[j]=v; } }
  static long b(long fp,int c){ return fp>>>8 ^ mod[(c^(int)fp)&255]; }
  static long i(long fp,int x){ for(int k=0;k<4;k++){ fp=b(fp,x); x>>>=8; } return fp; }
  static long s(long fp,String x){ fp=b(fp,ValueConstants.STRINGVALUE); fp=i(fp,x.length()); for(char c:x.toCharArray()) fp=b(fp,c); return fp; }
  static long of(Value v,long fp){
    if(v instanceof IntValue) return i(b(fp,ValueConstants.INTVALUE),((IntValue)v).val);
    if(v instanceof BoolValue) return b(b(fp,ValueConstants.BOOLVALUE),((BoolValue)v).val?'t':'f');
    if(v instanceof StringValue) return s(fp,((StringValue)v).val.toString());
    if(v instanceof TupleValue){ Value[] e=((TupleValue)v).elems; fp=i(b(fp,ValueConstants.FCNRCDVALUE),e.length); for(int k=0;k<e.length;k++) fp=of(e[k],i(b(fp,ValueConstants.INTVALUE),k+1)); return fp; }
    if(v instanceof RecordValue){ RecordValue r=(RecordValue)v; r.normalize(); fp=i(b(fp,ValueConstants.FCNRCDVALUE),r.names.length); for(int k=0;k<r.names.length;k++) fp=of(r.values[k],s(fp,r.names[k].toString())); return fp; }
    if(v instanceof FcnRcdValue){ FcnRcdValue f=(FcnRcdValue)v; f.normalize(); fp=i(b(fp,ValueConstants.FCNRCDVALUE),f.values.length); for(int k=0;k<f.values.length;k++) fp=of(f.values[k],f.intv==null?of(f.domain[k],fp):i(b(fp,ValueConstants.INTVALUE),k+f.intv.low)); return fp; }
    if(v instanceof SetEnumValue){ SetEnumValue q=(SetEnumValue)v; q.normalize(); fp=i(b(fp,ValueConstants.SETENUMVALUE),q.elems.size()); for(int k=0;k<q.elems.size();k++) fp=of(q.elems.elementAt(k),fp); return fp; }
    throw new RuntimeException(v.getClass().getName());
  }
  static Random r; static final String[] N={"a","b","cc","type","value","x1","y","proc","händler","","longer name with spaces"};
  static Value any(int deep){
    int k=r.nextInt(deep==0?3:8), n=r.nextInt(6);
    switch(k){ case 0: return IntValue.gen(r.nextInt(3)==0?r.nextInt():r.nextInt(20)-5); case 1: return r.nextBoolean()?BoolValue.ValTrue:BoolValue.ValFalse; case 2: return new StringValue(N[r.nextInt(N.length)]);
      case 3: case 4: { Value[] e=new Value[n]; for(int i=0;i<n;i++) e[i]=any(deep-1); return new TupleValue(e); }
      case 5: { List<String> l=new ArrayList<>(Arrays.asList(N)); Collections.shuffle(l,r); n++; UniqueString[] u=new UniqueString[n]; Value[] e=new Value[n]; for(int i=0;i<n;i++){ u[i]=UniqueString.uniqueStringOf(l.get(i)); e[i]=any(deep-1); } return new RecordValue(u,e,false); }
      case 6: { Value[] e=new Value[n]; for(int i=0;i<n;i++) e[i]=IntValue.gen(r.nextInt(9)); return new SetEnumValue(e,false); }
      default: { n++; Value[] e=new Value[n]; for(int i=0;i<n;i++) e[i]=any(deep-1); if(r.nextBoolean()){ int lo=r.nextInt(5)-2; return new FcnRcdValue(new IntervalValue(lo,lo+n-1),e); } Value[] d=new Value[n]; List<Integer> l=new ArrayList<>(); for(int i=0;i<12;i++) l.add(i); Collections.shuffle(l,r); for(int i=0;i<n;i++) d[i]=IntValue.gen(l.get(i)); return new FcnRcdValue(d,e,false); } }
  }
  static void parts(Value v,List<Value> l){ l.add(v); if(v instanceof TupleValue) for(Value x:((TupleValue)v).elems) parts(x,l); if(v instanceof RecordValue) for(Value x:((RecordValue)v).values) parts(x,l); if(v instanceof FcnRcdValue) for(Value x:((FcnRcdValue)v).values) parts(x,l); }
  public static void main(String[] a){
    if(a.length>2) System.load(a[2]); r=new Random(Long.parseLong(a[0])); long bad=0,asked=0; List<Value> kept=new ArrayList<>();
    for(int round=0;round<Integer.parseInt(a[1]);round++){
      int p=round%FP64.Polys.length; FP64.Init(p); init(FP64.Polys[p]);
      for(int x=0;x<60;x++){ Value v=any(1+r.nextInt(4)); if(kept.size()<200) kept.add(v); else kept.set(r.nextInt(200),v); }
      for(int x=0;x<400;x++){ List<Value> l=new ArrayList<>(); parts(kept.get(r.nextInt(kept.size())),l); Value v=l.get(r.nextInt(l.size())); long fp=r.nextInt(9)==0?r.nextInt(2):r.nextLong(); asked++; long w=v.fingerPrint(fp),o=of(v,fp); if(w!=o&&bad++<5) System.out.println("wrong: "+v+" after "+Long.toHexString(fp)+": "+Long.toHexString(w)+" for "+Long.toHexString(o)); }
    }
    System.out.println(asked+" fingerprints, "+bad+" wrong; with the instruction: "+stla.spec.Stamp.ON);
  }
}
