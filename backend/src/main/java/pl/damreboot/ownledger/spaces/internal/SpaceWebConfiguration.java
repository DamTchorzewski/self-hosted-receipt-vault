package pl.damreboot.ownledger.spaces.internal;

import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.PathParameter;
import java.util.List;
import java.util.Objects;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import pl.damreboot.ownledger.spaces.api.CurrentUser;
import pl.damreboot.ownledger.spaces.api.SpaceContext;

/**
 * Hands {@link SpaceContext} and {@link CurrentUser} to controller methods, runs {@link SpaceAccessInterceptor}, and
 * writes the role an endpoint needs into the OpenAPI contract as {@code x-space-role}.
 */
@Configuration(proxyBeanMethods = false)
class SpaceWebConfiguration implements WebMvcConfigurer {

    static final String ROLE_EXTENSION = "x-space-role";

    static {
        // Resolved from the request, not sent by the client: not part of the contract.
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(SpaceContext.class, CurrentUser.class);
    }

    private final SpaceAccessInterceptor access;
    private final Accounts accounts;

    SpaceWebConfiguration(SpaceAccessInterceptor access, Accounts accounts) {
        this.access = access;
        this.accounts = accounts;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(access).addPathPatterns("/api/**");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new SpaceContextResolver());
        resolvers.add(new CurrentUserResolver(accounts));
    }

    @Bean
    OperationCustomizer spaceRoleInContract() {
        return (operation, handler) -> {
            var takesSpace = java.util.Arrays.stream(handler.getMethodParameters())
                    .anyMatch(p -> p.getParameterType() == SpaceContext.class);
            if (!takesSpace) {
                return operation;
            }
            operation.addExtension(
                    ROLE_EXTENSION, SpaceAccessInterceptor.requiredRole(handler).name());
            var parameters = Objects.requireNonNullElse(
                    operation.getParameters(), List.<io.swagger.v3.oas.models.parameters.Parameter>of());
            if (parameters.stream().noneMatch(p -> "spaceId".equals(p.getName()))) {
                operation.addParametersItem(
                        new PathParameter().name("spaceId").required(true).schema(new StringSchema().format("uuid")));
            }
            return operation;
        };
    }

    private static final class SpaceContextResolver implements HandlerMethodArgumentResolver {
        @Override
        public boolean supportsParameter(MethodParameter parameter) {
            return parameter.getParameterType() == SpaceContext.class;
        }

        @Override
        public Object resolveArgument(
                MethodParameter parameter,
                @org.jspecify.annotations.Nullable ModelAndViewContainer mav,
                NativeWebRequest request,
                @org.jspecify.annotations.Nullable WebDataBinderFactory binders) {
            var context =
                    request.getAttribute(SpaceAccessInterceptor.CONTEXT_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
            if (context == null) {
                throw new IllegalStateException(
                        "SpaceContext is available only under a path with {spaceId}: " + parameter.getMethod());
            }
            return context;
        }
    }

    private static final class CurrentUserResolver implements HandlerMethodArgumentResolver {
        private final Accounts accounts;

        CurrentUserResolver(Accounts accounts) {
            this.accounts = accounts;
        }

        @Override
        public boolean supportsParameter(MethodParameter parameter) {
            return parameter.getParameterType() == CurrentUser.class;
        }

        @Override
        public Object resolveArgument(
                MethodParameter parameter,
                @org.jspecify.annotations.Nullable ModelAndViewContainer mav,
                NativeWebRequest request,
                @org.jspecify.annotations.Nullable WebDataBinderFactory binders) {
            return accounts.find(CurrentUsers.signedIn().userId())
                    .map(UserAccount::toCurrentUser)
                    .orElseThrow(() -> Problems.of(HttpStatus.UNAUTHORIZED, "unauthenticated", "Sign in first."));
        }
    }
}
