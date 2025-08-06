package com.example.usercrudapp.service;

import com.example.usercrudapp.entity.User;
import com.example.usercrudapp.exception.InvalidCountryException;
import com.example.usercrudapp.exception.ResourceNotFoundException;
import com.example.usercrudapp.repository.UserRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.transaction.annotation.Transactional;


import java.util.*;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RestTemplate restTemplate;

    private static final String COUNTRY_API = "https://restcountries.com/v3.1/name/";

    @Transactional
    @CircuitBreaker(name = "countryAPI", fallbackMethod = "countryFallback")
    @Override
    public User createUser(User user) {

        // Step 1: Check if email already exists
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new IllegalArgumentException("Email already exists: " + user.getEmail());
        }

        // Step 2: Validate country from external API
        String url = COUNTRY_API + user.getCountry();
        try {
            Object[] response = restTemplate.getForObject(url, Object[].class);
            if (response == null || response.length == 0) {
                throw new InvalidCountryException("Invalid country name: " + user.getCountry());
            }
        } catch (HttpClientErrorException.NotFound e) {
            throw new InvalidCountryException("Invalid country name: " + user.getCountry());
        }

        // Step 3: Save user
        return userRepository.save(user);
    }


    public User countryFallback(User user, Throwable t) {
        System.err.println("Fallback: " + t.getMessage());
        throw new RuntimeException("Service unavailable. Please try again later.");
    }



    @Override
    public User getUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    @Override
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Override
    public User updateUser(Long id, User user) {
        User old = getUser(id);
        old.setName(user.getName());
        old.setEmail(user.getEmail());
        old.setCountry(user.getCountry());
        return userRepository.save(old);
    }

    @Override
    public void deleteUser(Long id) {
        User user = getUser(id);
        userRepository.delete(user);
    }
}
