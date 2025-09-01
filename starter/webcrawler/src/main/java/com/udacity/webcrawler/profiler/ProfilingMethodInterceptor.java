package com.udacity.webcrawler.profiler;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

final class ProfilingMethodInterceptor implements InvocationHandler {

    private final Clock clock;
    private final Object delegate;
    private final ProfilingState state;

    ProfilingMethodInterceptor(Clock clock, Object delegate, ProfilingState state) {
        this.clock = Objects.requireNonNull(clock);
        this.delegate = Objects.requireNonNull(delegate);
        this.state = Objects.requireNonNull(state);
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        if (method.getName().equals("equals") && method.getParameterCount() == 1) {
            return Objects.equals(delegate, args[0]);
        }

        Object result;
        Instant startTime = null;
        boolean isProfiled = method.isAnnotationPresent(Profiled.class);

        if (isProfiled) {
            startTime = clock.instant();
        }

        try {
            result = method.invoke(delegate, args);
        } catch (InvocationTargetException ex) {
            if (isProfiled) {
                Duration duration = Duration.between(startTime, clock.instant());
                state.record(delegate.getClass(), method, duration);
            }
            throw ex.getCause();
        }

        if (isProfiled) {
            Duration duration = Duration.between(startTime, clock.instant());
            state.record(delegate.getClass(), method, duration);
        }

        return result;
    }
}
