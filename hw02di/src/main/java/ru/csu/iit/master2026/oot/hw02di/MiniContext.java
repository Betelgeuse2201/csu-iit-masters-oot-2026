package ru.csu.iit.master2026.oot.hw02di;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Свой маленький Spring: контейнер, который читает классы конфигурации с методами {@link Bean}.
 *
 * <ul>
 *   <li>объект каждого класса конфигурации создаётся конструктором без параметров;</li>
 *   <li>бин — результат метода с {@link Bean}; имя бина — имя метода; тип — объявленный тип результата;</li>
 *   <li>зависимости бина — параметры метода, контейнер находит их по типу;</li>
 *   <li>бины создаются в конструкторе контекста, по одному экземпляру; с {@link Prototype} — новый
 *       объект на каждый {@link #getBean} и на каждое внедрение;</li>
 *   <li>бины типа {@link BeanPostProcessor} создаются первыми и получают каждый следующий бин;</li>
 *   <li>цикл зависимостей — {@link IllegalStateException} с путём из имён бинов: {@code a → b → a}.</li>
 * </ul>
 */
public final class MiniContext {

    private final List<BeanDefinition> definitions = new ArrayList<>();
    private final List<BeanPostProcessor> processors = new ArrayList<>();

    public MiniContext(Class<?>... configs) {
        for (Class<?> configType : configs) {
            Object config = createConfig(configType);
            Arrays.stream(configType.getDeclaredMethods())
                    .filter(method -> method.isAnnotationPresent(Bean.class))
                    .sorted(Comparator.comparing(Method::getName))
                    .map(method -> new BeanDefinition(config, method))
                    .forEach(definitions::add);
        }
        for (BeanDefinition definition : definitions) {
            if (definition.isPostProcessor()) {
                processors.add((BeanPostProcessor) createBean(definition, new ArrayList<>()));
            }
        }
        for (BeanDefinition definition : definitions) {
            if (!definition.isPrototype() && !definition.isPostProcessor()) {
                createBean(definition, new ArrayList<>());
            }
        }
        Set<BeanDefinition> checkedPrototypes = new HashSet<>();
        for (BeanDefinition definition : definitions) {
            if (definition.isPrototype()) {
                checkPrototypeCycle(definition, new ArrayList<>(), checkedPrototypes);
            }
        }
    }

    /**
     * Бин этого типа или его подтипа. Ни одного — {@link IllegalStateException} с текстом
     * {@code Нет бина типа <Тип>}; больше одного — {@link IllegalStateException}, в тексте имена всех кандидатов.
     */
    public <T> T getBean(Class<T> type) {
        return type.cast(resolve(type, new ArrayList<>()));
    }

    private Object resolve(Class<?> type, List<BeanDefinition> path) {
        List<BeanDefinition> candidates = candidates(type);
        Map<BeanDefinition, Object> prototypes = new HashMap<>();
        if (candidates.size() > 1 && !processors.isEmpty()) {
            candidates = candidates.stream()
                    .filter(definition -> !definition.isPrototype() || definition.isPostProcessor()
                            || type.isInstance(prototypes.computeIfAbsent(
                                    definition, candidate -> createBean(candidate, path))))
                    .toList();
        }
        if (candidates.isEmpty()) {
            throw missingBean(type);
        }
        if (candidates.size() > 1) {
            List<String> names = candidates.stream().map(BeanDefinition::name).toList();
            throw new IllegalStateException("Несколько бинов типа " + type.getSimpleName() + ": " + names);
        }
        BeanDefinition selected = candidates.getFirst();
        Object bean = prototypes.get(selected);
        if (bean == null) {
            bean = createBean(selected, path);
        }
        if (!type.isInstance(bean)) {
            throw missingBean(type);
        }
        return bean;
    }

    private List<BeanDefinition> candidates(Class<?> type) {
        return definitions.stream()
                .filter(definition -> type.isAssignableFrom(definition.factory.getReturnType()))
                .filter(definition -> definition.singleton == null || type.isInstance(definition.singleton))
                .toList();
    }

    private Object createBean(BeanDefinition definition, List<BeanDefinition> path) {
        if (definition.singleton != null) {
            return definition.singleton;
        }
        enter(definition, path);
        try {
            Method factory = definition.factory;
            Object[] arguments = Arrays.stream(factory.getParameterTypes())
                    .map(type -> resolve(type, path))
                    .toArray();
            factory.setAccessible(true);
            Object bean = factory.invoke(definition.config, arguments);
            if (!definition.isPostProcessor()) {
                for (BeanPostProcessor processor : processors) {
                    bean = processor.afterInit(bean, definition.name());
                }
            }
            Objects.requireNonNull(bean, "Бин " + definition.name() + " не создан");
            if (!definition.isPrototype()) {
                definition.singleton = bean;
            }
            return bean;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Не удалось создать бин " + definition.name(), e);
        } finally {
            path.removeLast();
        }
    }

    private void checkPrototypeCycle(BeanDefinition definition, List<BeanDefinition> path,
                                     Set<BeanDefinition> checked) {
        if (checked.contains(definition)) {
            return;
        }
        enter(definition, path);
        try {
            for (Class<?> type : definition.factory.getParameterTypes()) {
                List<BeanDefinition> candidates = candidates(type);
                if (candidates.size() == 1 && candidates.getFirst().isPrototype()) {
                    checkPrototypeCycle(candidates.getFirst(), path, checked);
                }
            }
            checked.add(definition);
        } finally {
            path.removeLast();
        }
    }

    private static void enter(BeanDefinition definition, List<BeanDefinition> path) {
        int start = path.indexOf(definition);
        if (start >= 0) {
            List<String> cycle = path.subList(start, path.size()).stream().map(BeanDefinition::name).toList();
            throw new IllegalStateException(String.join(" → ", cycle) + " → " + definition.name());
        }
        path.add(definition);
    }

    private static Object createConfig(Class<?> type) {
        try {
            var constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Не удалось создать конфигурацию " + type.getSimpleName(), e);
        }
    }

    private static IllegalStateException missingBean(Class<?> type) {
        return new IllegalStateException("Нет бина типа " + type.getSimpleName());
    }

    private static final class BeanDefinition {
        private final Object config;
        private final Method factory;
        private Object singleton;

        private BeanDefinition(Object config, Method factory) {
            this.config = config;
            this.factory = factory;
        }

        String name() {
            return factory.getName();
        }

        boolean isPostProcessor() {
            return BeanPostProcessor.class.isAssignableFrom(factory.getReturnType());
        }

        boolean isPrototype() {
            return factory.isAnnotationPresent(Prototype.class);
        }
    }
}
