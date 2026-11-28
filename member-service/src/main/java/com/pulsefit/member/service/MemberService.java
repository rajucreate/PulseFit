package com.pulsefit.member.service;

import com.pulsefit.member.dto.*;
import com.pulsefit.member.exception.ResourceNotFoundException;
import com.pulsefit.member.model.Member;
import com.pulsefit.member.repository.MemberRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MemberService {
  private final MemberRepository repository;

  public MemberService(MemberRepository repository) {
    this.repository = repository;
  }

  public MemberResponse register(RegisterMemberRequest request) {
    String email = blankToNull(request.email());
    if (email != null && repository.existsByEmail(email)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
    }
    if (repository.existsByContact(request.contact())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Phone number is already registered");
    }
    Member member =
        new Member(
            request.name().trim(),
            email,
            request.contact().trim(),
            request.dateOfBirth(),
            com.pulsefit.member.model.MemberStatus.ACTIVE);
    member.applyBodyMetrics(
        blankToNull(request.gender()),
        request.heightCm(),
        request.weightKg(),
        BmiCalculator.calculate(request.weightKg(), request.heightCm()));
    return response(repository.save(member));
  }

  public MemberResponse create(MemberRequest request) {
    if (request.email() != null && repository.existsByEmail(request.email())) {
      throw new IllegalArgumentException("Email already in use: " + request.email());
    }
    return response(
        repository.save(
            new Member(
                request.name(),
                request.email(),
                request.contact(),
                request.dateOfBirth(),
                request.status())));
  }

  public List<MemberResponse> findAll() {
    return repository.findAll().stream().map(this::response).toList();
  }

  public MemberResponse findById(Long id) {
    return response(
        repository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Member not found: " + id)));
  }

  public MemberResponse findByEmail(String email) {
    return response(
        repository
            .findByEmail(email)
            .orElseThrow(() -> new ResourceNotFoundException("Member not found with email: " + email)));
  }

  public MemberResponse update(Long id, MemberRequest request) {
    Member member =
        repository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Member not found: " + id));
    if (repository.existsByEmailAndIdNot(request.email(), id)) {
      throw new IllegalArgumentException("Email already in use: " + request.email());
    }
    member.update(
        request.name(),
        request.email(),
        request.contact(),
        request.dateOfBirth(),
        request.status());
    return response(repository.save(member));
  }

  public void delete(Long id) {
    if (!repository.existsById(id)) throw new ResourceNotFoundException("Member not found: " + id);
    repository.deleteById(id);
  }

  private MemberResponse response(Member m) {
    return new MemberResponse(
        m.getId(),
        m.getName(),
        m.getEmail(),
        m.getContact(),
        m.getDateOfBirth(),
        m.getStatus(),
        m.getCreatedAt(),
        m.getGender(),
        m.getHeightCm(),
        m.getWeightKg(),
        m.getBmi());
  }

  private static String blankToNull(String value) {
    if (value == null || value.isBlank()) return null;
    return value.trim();
  }
}
