import java.lang.reflect.*;
public class Run { public static void main(String[] a) throws Exception {
  int pass=0, fail=0;
  for (String cn : a) { Class<?> c = Class.forName(cn); Constructor<?> k = c.getDeclaredConstructor(); k.setAccessible(true);
    for (Method m : c.getDeclaredMethods()) if (m.isAnnotationPresent(org.junit.jupiter.api.Test.class)) {
      m.setAccessible(true);
      try { m.invoke(k.newInstance()); pass++; } catch (InvocationTargetException e) { fail++; System.out.println("FAIL " + cn + "." + m.getName() + ": " + e.getCause()); } } }
  System.out.println("RESULT passed=" + pass + " failed=" + fail); System.exit(fail==0?0:1); } }
