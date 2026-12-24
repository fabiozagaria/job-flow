package com.main_project.jobflow.processors;

import com.main_project.jobflow.models.JobInput;
import com.main_project.jobflow.models.JobResult;

public interface Processor<I extends JobInput, O extends JobResult> {

    // I generics non esistono a runtime: il tipo gestito va dichiarato, serve al ProcessorRegistry.
    Class<I> inputType();

    O process(I input);
}
