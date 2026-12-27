import java.lang.reflect.*; import java.nio.file.*; import java.util.*; import java.util.zip.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.Type;
/** Laedt die echte API; native Methoden und fehlende net.jiw-Klassen gehen an Rec.call. */
public class Lader extends ClassLoader implements Opcodes {
    final Map<String,byte[]> k=new HashMap<>(); final Map<String,Set<String>> m=new HashMap<>(),f=new HashMap<>();
    Lader(String jar,String... dirs) throws Exception{ super(Lader.class.getClassLoader());
        try(ZipFile z=new ZipFile(jar)){ for(var e:Collections.list(z.entries())) if(e.getName().endsWith(".class")) k.put(e.getName().replace(".class",""),z.getInputStream(e).readAllBytes()); }
        for(byte[] b:k.values()) new ClassReader(b).accept(new ClassVisitor(ASM8){ public MethodVisitor visitMethod(int a,String n,String d,String s,String[] x){ return new MethodVisitor(ASM8){
            public void visitMethodInsn(int op,String o,String n2,String d2,boolean i){ if(o.startsWith("net/jiw")) m.computeIfAbsent(o,q->new TreeSet<>()).add((op==INVOKESTATIC?"s":"v")+n2+" "+d2); }
            public void visitFieldInsn(int op,String o,String n2,String d2){ if(o.startsWith("net/jiw")) f.computeIfAbsent(o,q->new TreeSet<>()).add(n2+" "+d2); } }; } },0);
        for(String d:dirs) try(var s=Files.walk(Path.of(d))){ for(Path p:s.filter(x->x.toString().endsWith(".class")).toList()) k.put(Path.of(d).relativize(p).toString().replace(".class",""),Files.readAllBytes(p)); }
    }
    protected Class<?> loadClass(String n,boolean r) throws ClassNotFoundException{
        synchronized(getClassLoadingLock(n)){ Class<?> c=findLoadedClass(n); String i=n.replace('.','/');
            if(c==null&&k.containsKey(i)){ byte[] b=i.startsWith("net/")?um(k.get(i),i):k.get(i); c=defineClass(n,b,0,b.length); }
            else if(c==null&&i.startsWith("net/jiw")){ byte[] b=neu(i); c=defineClass(n,b,0,b.length); }
            return c!=null?c:super.loadClass(n,r); } }
    byte[] um(byte[] b,String o){ ClassReader r=new ClassReader(b); ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        r.accept(new ClassVisitor(ASM8,w){ public MethodVisitor visitMethod(int a,String n,String d,String s,String[] x){ if((a&ACC_NATIVE)==0) return super.visitMethod(a,n,d,s,x); MethodVisitor v=super.visitMethod(a&~ACC_NATIVE,n,d,s,x); koerper(v,o,n,d,(a&ACC_STATIC)!=0); return null; } },0); return w.toByteArray(); }
    static void koerper(MethodVisitor v,String o,String n,String d,boolean st){ v.visitCode(); v.visitLdcInsn(o); v.visitLdcInsn(n); if(st) v.visitInsn(ACONST_NULL); else v.visitVarInsn(ALOAD,0);
        Type[] t=Type.getArgumentTypes(d); v.visitLdcInsn(t.length); v.visitTypeInsn(ANEWARRAY,"java/lang/Object"); int l=st?0:1;
        for(int i=0;i<t.length;i++){ v.visitInsn(DUP); v.visitLdcInsn(i); v.visitVarInsn(t[i].getOpcode(ILOAD),l); l+=t[i].getSize(); String w=wr(t[i]); if(w!=null) v.visitMethodInsn(INVOKESTATIC,w,"valueOf","("+t[i].getDescriptor()+")L"+w+";",false); v.visitInsn(AASTORE); }
        Type r=Type.getReturnType(d); v.visitLdcInsn(r.getDescriptor()); v.visitMethodInsn(INVOKESTATIC,"Rec","call","(Ljava/lang/String;Ljava/lang/String;Ljava/lang/Object;[Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Object;",false);
        String w=wr(r); if(r.getSort()==Type.VOID){ v.visitInsn(POP); v.visitInsn(RETURN); } else if(w!=null){ v.visitTypeInsn(CHECKCAST,w); v.visitMethodInsn(INVOKEVIRTUAL,w,r.getClassName()+"Value","()"+r.getDescriptor(),false); v.visitInsn(r.getOpcode(IRETURN)); } else { v.visitTypeInsn(CHECKCAST,r.getInternalName()); v.visitInsn(ARETURN); }
        v.visitMaxs(0,0); v.visitEnd(); }
    static String wr(Type t){ return switch(t.getSort()){ case Type.INT->"java/lang/Integer"; case Type.BOOLEAN->"java/lang/Boolean"; case Type.BYTE->"java/lang/Byte"; case Type.SHORT->"java/lang/Short"; case Type.CHAR->"java/lang/Character"; case Type.LONG->"java/lang/Long"; case Type.FLOAT->"java/lang/Float"; case Type.DOUBLE->"java/lang/Double"; default->null; }; }
    byte[] neu(String i){ ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS); boolean en=i.contains("$")&&f.containsKey(i); w.visit(V17,ACC_PUBLIC,i,null,"java/lang/Object",null);
        for(String s:f.getOrDefault(i,Set.of())){ String[] t=s.split(" "); w.visitField(ACC_PUBLIC|ACC_STATIC,t[0],t[1],null,null).visitEnd(); }
        for(String s:m.getOrDefault(i,Set.of())){ String[] t=s.substring(1).split(" "); if(t[0].startsWith("<")) continue; boolean st=s.charAt(0)=='s'; koerper(w.visitMethod(ACC_PUBLIC|(st?ACC_STATIC:0),t[0],t[1],null,null),i,t[0],t[1],st); }
        w.visitEnd(); return w.toByteArray(); }
    public static void main(String[] a) throws Exception{ Lader l=new Lader(a[0],a[1],a[2]); l.loadClass("Probe").getMethod("main",String[].class).invoke(null,(Object)new String[]{a[3]}); }
}
