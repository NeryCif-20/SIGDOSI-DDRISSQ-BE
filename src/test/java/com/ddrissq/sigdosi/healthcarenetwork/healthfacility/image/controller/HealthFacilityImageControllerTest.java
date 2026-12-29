package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.controller;

import com.ddrissq.sigdosi.common.error.ErrorDescriptor;
import com.ddrissq.sigdosi.common.error.HttpErrorDescriptor;
import com.ddrissq.sigdosi.common.exception.BaseException;
import com.ddrissq.sigdosi.common.exception.BusinessRuleException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.file.storage.error.StorageErrorDescriptor;
import com.ddrissq.sigdosi.common.file.storage.exception.StorageOperationException;
import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.error.HealthFacilityErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.dto.HealthFacilityImageCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.dto.HealthFacilityImageResponse;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.error.HealthFacilityImageErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.service.HealthFacilityImageService;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support.ImageContentTestData;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.List;
import java.util.stream.Stream;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support.HealthFacilityImageTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@RequiredArgsConstructor
@WebMvcTest(controllers = HealthFacilityImageController.class)
class HealthFacilityImageControllerTest {

    private static final String BASE_URL = "/v1/health-facilities/{healthFacilityId}/images";

    private final MockMvcTester mockMvcTester;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private HealthFacilityImageService service;

    @Test
    @DisplayName(value = "Devuelve 200 OK y las imágenes del establecimiento")
    void givenImages_whenGet_thenReturns200AndList() {
        // Given
        given(service.get(FACILITY_ID)).willReturn(List.of(new HealthFacilityImageResponse(ID, PATH)));
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL, FACILITY_ID)
                .with(jwt())
                .exchange();
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.OK)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .extractingPath("$[0].path")
                .isEqualTo(PATH);
        verify(service).get(FACILITY_ID);
    }

    @Test
    @DisplayName(value = "Devuelve 404 NOT FOUND cuando el establecimiento no existe")
    void givenNonExistingFacility_whenGet_thenReturns404NotFound() {
        // Given
        ResourceNotFoundException exception = new ResourceNotFoundException(
                HealthFacilityErrorDescriptor.NOT_FOUND);
        given(service.get(FACILITY_ID)).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = mockMvcTester.get()
                .uri(BASE_URL, FACILITY_ID)
                .with(jwt())
                .exchange();
        // Then
        assertProblem(result, HttpStatus.NOT_FOUND, HealthFacilityErrorDescriptor.NOT_FOUND);
        verify(service).get(FACILITY_ID);
    }

    @ParameterizedTest
    @MethodSource(value = "allowedImages")
    @DisplayName(value = "Devuelve 201 CREATED para imágenes JPEG, PNG y WEBP")
    void givenAllowedImage_whenCreate_thenReturns201Created(byte[] content) {
        // Given
        given(service.create(eq(FACILITY_ID), any(HealthFacilityImageCreateRequest.class)))
                .willReturn(new HealthFacilityImageResponse(ID, PATH));
        // When
        MvcTestResult result = upload(content);
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.CREATED)
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .extractingPath("$.id")
                .isEqualTo(ID.toString());
        verify(service).create(eq(FACILITY_ID), any(HealthFacilityImageCreateRequest.class));
    }

    @Test
    @DisplayName(value = "Admite una imagen del tamaño máximo exacto")
    void givenImageOfMaximumSize_whenCreate_thenReturns201Created() {
        // Given
        given(service.create(eq(FACILITY_ID), any(HealthFacilityImageCreateRequest.class)))
                .willReturn(new HealthFacilityImageResponse(ID, PATH));
        // When
        MvcTestResult result = upload(ImageContentTestData.pngOfSize(MAX_BYTES));
        // Then
        assertThat(result)
                .hasStatus(HttpStatus.CREATED)
                .hasContentType(MediaType.APPLICATION_JSON);
        verify(service).create(eq(FACILITY_ID), any(HealthFacilityImageCreateRequest.class));
    }

    @ParameterizedTest
    @MethodSource(value = "rejectedContents")
    @DisplayName(value = "Devuelve 400 BAD REQUEST para archivos vacíos, demasiado grandes o de otro tipo")
    void givenRejectedContent_whenCreate_thenReturns400BadRequest(byte[] content) {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = upload(content);
        // Then
        assertInvalidImage(result, descriptor);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando no se envía el archivo")
    void givenNoFile_whenCreate_thenReturns400BadRequest() {
        // Given
        ErrorDescriptor descriptor = givenValidationMessage();
        // When
        MvcTestResult result = mockMvcTester.post()
                .uri(BASE_URL, FACILITY_ID)
                .multipart()
                .with(jwt())
                .exchange();
        // Then
        assertInvalidImage(result, descriptor);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName(value = "Devuelve 400 BAD REQUEST cuando se alcanzó el límite de imágenes")
    void givenFullFacility_whenCreate_thenReturns400BadRequest() {
        // Given
        BusinessRuleException exception = new BusinessRuleException(
                HealthFacilityImageErrorDescriptor.LIMIT_EXCEEDED);
        given(service.create(eq(FACILITY_ID), any(HealthFacilityImageCreateRequest.class))).willThrow(exception);
        given(messageService.getMessage(exception.getMessage(), exception.getArguments()))
                .willReturn(exception.getMessage());
        // When
        MvcTestResult result = upload(ImageContentTestData.png());
        // Then
        assertProblem(result, HttpStatus.BAD_REQUEST, HealthFacilityImageErrorDescriptor.LIMIT_EXCEEDED);
        verify(service).create(eq(FACILITY_ID), any(HealthFacilityImageCreateRequest.class));
    }

    @Test
    @DisplayName(value = "Devuelve 500 cuando el almacenamiento no puede guardar el archivo")
    void givenStorageFailure_whenCreate_thenReturns500() {
        // Given
        StorageOperationException exception = new StorageOperationException(StorageErrorDescriptor.SAVE_FAILED);
        given(service.create(eq(FACILITY_ID), any(HealthFacilityImageCreateRequest.class))).willThrow(exception);
        givenMessage(exception);
        // When
        MvcTestResult result = upload(ImageContentTestData.png());
        // Then
        assertProblem(result, HttpStatus.INTERNAL_SERVER_ERROR, StorageErrorDescriptor.SAVE_FAILED);
        verify(service).create(eq(FACILITY_ID), any(HealthFacilityImageCreateRequest.class));
    }

    @Test
    @DisplayName(value = "Devuelve 202 ACCEPTED al eliminar una imagen")
    void givenExistingImage_whenDelete_thenReturns202Accepted() {
        // When
        MvcTestResult result = delete();
        // Then
        assertThat(result).hasStatus(HttpStatus.ACCEPTED);
        verify(service).delete(FACILITY_ID, ID);
    }

    @Test
    @DisplayName(value = "Devuelve 404 NOT FOUND cuando la imagen no pertenece al establecimiento")
    void givenUnknownImage_whenDelete_thenReturns404NotFound() {
        // Given
        ResourceNotFoundException exception = new ResourceNotFoundException(
                HealthFacilityImageErrorDescriptor.NOT_FOUND);
        willThrow(exception).given(service).delete(FACILITY_ID, ID);
        givenMessage(exception);
        // When
        MvcTestResult result = delete();
        // Then
        assertProblem(result, HttpStatus.NOT_FOUND, HealthFacilityImageErrorDescriptor.NOT_FOUND);
        verify(service).delete(FACILITY_ID, ID);
    }

    static Stream<byte[]> allowedImages() {
        return Stream.of(ImageContentTestData.jpeg(), ImageContentTestData.png(), ImageContentTestData.webp());
    }

    static Stream<byte[]> rejectedContents() {
        return Stream.of(
                new byte[0],
                ImageContentTestData.pngOfSize(MAX_BYTES + 1),
                "esto no es una imagen".getBytes());
    }

    private MvcTestResult upload(byte[] content) {
        // The declared type is always PNG: the content is what has to be validated.
        return mockMvcTester.post()
                .uri(BASE_URL, FACILITY_ID)
                .multipart()
                .file(new MockMultipartFile("image", "imagen.png", MediaType.IMAGE_PNG_VALUE, content))
                .with(jwt())
                .exchange();
    }

    private MvcTestResult delete() {
        return mockMvcTester.delete()
                .uri(BASE_URL + "/{id}", FACILITY_ID, ID)
                .with(jwt())
                .exchange();
    }

    private void givenMessage(BaseException exception) {
        given(messageService.getMessage(exception.getMessage()))
                .willReturn(exception.getMessage());
    }

    private ErrorDescriptor givenValidationMessage() {
        ErrorDescriptor descriptor = HttpErrorDescriptor.REQUEST_VALIDATION_FAILED;
        given(messageService.getMessage(descriptor.messageKey()))
                .willReturn(descriptor.messageKey());
        return descriptor;
    }

    private void assertInvalidImage(MvcTestResult result, ErrorDescriptor descriptor) {
        assertProblem(result, HttpStatus.BAD_REQUEST, descriptor);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.errors.image")
                .isNotNull();
    }

    private void assertProblem(MvcTestResult result, HttpStatus status, ErrorDescriptor descriptor) {
        assertThat(result)
                .hasStatus(status)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.detail")
                .isEqualTo(descriptor.messageKey());
    }

}
