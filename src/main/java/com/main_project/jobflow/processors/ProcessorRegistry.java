package com.main_project.jobflow.processors;

import com.main_project.jobflow.models.JobInput;
import com.main_project.jobflow.models.JobResult;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Trova il processor dal tipo concreto dell'input. Un processor nuovo si registra da solo: basta che sia un bean.
@Component
public class ProcessorRegistry {

    private final Map<Class<?>, Processor<?, ?>> processors = new HashMap<>();

    public ProcessorRegistry(List<Processor<?, ?>> processors) {
        for (Processor<?, ?> processor : processors) {
            if (this.processors.putIfAbsent(processor.inputType(), processor) != null) {
                throw new IllegalStateException("Più processor per " + processor.inputType().getSimpleName());
            }
        }
    }

    // Cast sicuro: la chiave è l'inputType() del processor, quindi accetta proprio la classe di input.
    @SuppressWarnings("unchecked")
    public <I extends JobInput> Processor<I, ? extends JobResult> resolve(I input) {
        Processor<?, ?> processor = processors.get(input.getClass());
        if (processor == null) {
            throw new IllegalStateException("Nessun processor per " + input.getClass().getSimpleName());
        }
        return (Processor<I, ? extends JobResult>) processor;
    }
}
