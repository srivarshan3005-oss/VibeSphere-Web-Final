package org.junit.jupiter.api;
public final class Assertions {
  public static void assertTrue(boolean c){ if(!c) throw new AssertionError("expected true"); }
  public static void assertTrue(boolean c,String m){ if(!c) throw new AssertionError(m); }
  public static void assertFalse(boolean c){ if(c) throw new AssertionError("expected false"); }
  public static void assertFalse(boolean c,String m){ if(c) throw new AssertionError(m); }
  public static void assertEquals(Object e,Object a){ if(!java.util.Objects.equals(e,a)) throw new AssertionError("expected <"+e+"> but was <"+a+">"); }
  public static void assertEquals(int e,int a){ if(e!=a) throw new AssertionError("expected <"+e+"> but was <"+a+">"); }
  public static void assertNull(Object o){ if(o!=null) throw new AssertionError("expected null but was "+o); }
}
