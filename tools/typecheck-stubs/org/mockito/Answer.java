package org.mockito; public interface Answer<T> { T answer(InvocationOnMock i) throws Throwable; }
