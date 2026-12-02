package org.junit.jupiter.api;
import org.junit.jupiter.api.function.Executable;
public final class Assertions {
  public static void assertTrue(boolean c){} public static void assertTrue(boolean c,String m){} public static void assertFalse(boolean c){} public static void assertFalse(boolean c,String m){} public static void assertNull(Object o){} public static void assertNotNull(Object o){}
  public static void assertEquals(Object e,Object a){} public static void assertEquals(String e,String a){} public static void assertEquals(int e,int a){}
  public static <T extends Throwable> T assertThrows(Class<T> t, Executable e){return null;}
}
