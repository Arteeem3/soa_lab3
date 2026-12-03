package ru.itmo.soa.starship.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

@Component
public class InstanceHeaderFilter extends OncePerRequestFilter {

    @Value("${server.port:21139}")
    private String serverPort;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        response.setHeader("X-Starship-Instance", "starship-service:" + serverPort);
        filterChain.doFilter(request, response);
    }
}

