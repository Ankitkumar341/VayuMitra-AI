package in.vayumitra.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class UserProfileRepositoryTest {

    @Autowired
    private UserProfileRepository repository;

    @Test
    void shouldPersistAndFindUserProfileByEmail() {
        UserProfileEntity saved = repository.save(
                new UserProfileEntity("uid-101", "ankit@vayumitra.in", "Ankit Sharma", "Delhi, NCR", true));

        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();

        var found = repository.findByEmailIgnoreCase("ANKIT@VAYUMITRA.IN");
        assertThat(found).isPresent();
        assertThat(found.get().getUid()).isEqualTo("uid-101");
        assertThat(found.get().getFullName()).isEqualTo("Ankit Sharma");
        assertThat(found.get().isEmailVerified()).isTrue();
    }
}
