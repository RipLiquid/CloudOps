package io.github.ripliquid.cloudops.lambda;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import com.amazonaws.serverless.exceptions.ContainerInitializationException;
import com.amazonaws.serverless.proxy.model.AwsProxyResponse;
import com.amazonaws.serverless.proxy.model.HttpApiV2ProxyRequest;
import com.amazonaws.serverless.proxy.spring.SpringBootLambdaContainerHandler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestStreamHandler;

import io.github.ripliquid.cloudops.CloudopsApplication;

public class StreamLambdaHandler implements RequestStreamHandler {

    private static final SpringBootLambdaContainerHandler<
            HttpApiV2ProxyRequest,
            AwsProxyResponse
            > handler;

    static {
        try {
            handler =
                    SpringBootLambdaContainerHandler
                            .getHttpApiV2ProxyHandler(
                                    CloudopsApplication.class
                            );

            handler.stripBasePath(System.getenv().getOrDefault("CLOUDOPS_API_STAGE", "prod"));

        } catch (ContainerInitializationException e) {
            throw new RuntimeException(
                    "Could not initialize CloudOps",
                    e
            );
        }
    }

    @Override
    public void handleRequest(
            InputStream inputStream,
            OutputStream outputStream,
            Context context
    ) throws IOException {

        handler.proxyStream(
                inputStream,
                outputStream,
                context
        );
    }
}
