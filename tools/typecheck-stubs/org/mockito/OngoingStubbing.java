package org.mockito; public interface OngoingStubbing<T> { OngoingStubbing<T> thenReturn(T t); OngoingStubbing<T> thenAnswer(Answer<?> a); }
