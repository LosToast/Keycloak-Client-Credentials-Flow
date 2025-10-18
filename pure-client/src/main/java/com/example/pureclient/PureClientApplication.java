package com.example.pureclient;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.client.*;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.web.client.RestTemplate;

/*
* Big Picture
* This Spring Boot configuration:
* Sets up a secure connection to another service using OAuth2 and Client Credentials Grant (where a machine logs in without a user).
* Uses Keycloak as the authorization server.
* Gets an access token, adds it to a request header, and makes a REST API call to another service.
* */
@SpringBootApplication
public class PureClientApplication {

    public static void main(String[] args) {
        SpringApplication.run(PureClientApplication.class, args);
    }

    @Bean
    public RestTemplate template(){
        return new RestTemplate();
    }

/*
*
* This code defines a Spring Bean that provides a way to store and
* manage authorized OAuth2 clients (like Google, GitHub, etc.) in memory.
*
* What is OAuth2AuthorizedClientService?
* It's a service that keeps track of:
* Which user has logged in using OAuth2,
* What tokens (access token, refresh token) they got,
* Which provider they used (like Google, Facebook, etc.).
*
* */
    @Bean
    public OAuth2AuthorizedClientService oAuth2AuthorizedClientService(ClientRegistrationRepository clientRegistrationRepository){
        return new InMemoryOAuth2AuthorizedClientService(clientRegistrationRepository);
    }
    /*
    * It creates and configures an OAuth2AuthorizedClientManager,
    * which is used in Spring Security to manage OAuth2 tokens — especially for non-login scenarios,
    * like calling APIs using the app's own credentials (e.g. client credentials flow).
    *
    * */

    @Bean
    public OAuth2AuthorizedClientManager oAuth2AuthorizedClientManager(
            /*
             * ClientRegistrationRepository: Holds your OAuth2 client config (like client ID, secret, token URLs, etc.)
             * OAuth2AuthorizedClientService: Stores and retrieves authorized clients (tokens). In your case, likely in-memory.
             * */
            ClientRegistrationRepository clientRegistrationRepository,
            OAuth2AuthorizedClientService clientService
    ){
        /*
        * Creating an instance of AuthorizedClientServiceOAuth2AuthorizedClientManager.
        * This class:
        *   Knows how to manage authorized clients (OAuth2 clients),
        *   Uses the registration info (e.g. for Google, GitHub, etc.),
        *   Stores and retrieves tokens using the OAuth2AuthorizedClientService.
        * */
        var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(
                clientRegistrationRepository,
                clientService
        );

        OAuth2AuthorizedClientProvider provider = OAuth2AuthorizedClientProviderBuilder.builder()
                /*
                * .clientCredentials() means you're using the Client Credentials flow:
                * This is for machine-to-machine or backend service-to-service communication.
                * There’s no user involved — the app itself authenticates using client ID and secret.
                * */
                .clientCredentials()
                .build();

        manager.setAuthorizedClientProvider(provider);
        return manager;
    }

    @Bean
    public CommandLineRunner run(
            OAuth2AuthorizedClientManager manager ,
            RestTemplate rest,
            @Value("${service2.url}") String serviceUrl
    ) {
        return args -> {
            /*
            * OAuth2AuthorizeRequest: This is a request to get a token.
            * "keycloak-client": This must match the client ID in your application.yml or application.properties.
            * "machine": A dummy user name, needed even in client credentials flow (there’s no real user).
            * */
            var authRequest = OAuth2AuthorizeRequest
                    .withClientRegistrationId("keycloak-client")
                    .principal("machine")
                    .build();

            var client = manager.authorize(authRequest);
            String token = client.getAccessToken().getTokenValue();

            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(token);

            var restResponse = rest.exchange(
                    serviceUrl + "/data",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    String.class
            );

            System.out.println(restResponse);

        };
    }

}
