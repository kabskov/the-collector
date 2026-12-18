package app.services;

import app.daos.CategoryDAO;
import app.daos.FindDAO;
import app.daos.UserDAO;
import app.dtos.FindDTO;
import app.dtos.FindSpotDTO;
import app.entities.Category;
import app.entities.Find;
import app.entities.User;
import app.exceptions.ApiException;
import app.mappers.FindMapper;
import app.mappers.FindSpotMapper;
import jakarta.persistence.EntityManagerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;

public class FindService {

    private static final Logger logger = LoggerFactory.getLogger(FindService.class);

    private final FindSpotService findSpotService = new FindSpotService();
    private final UserDAO userDAO;
    private final CategoryDAO categoryDAO;
    private final FindDAO findDAO;

    public FindService(EntityManagerFactory emf) {
        this.userDAO = new UserDAO(emf);
        this.categoryDAO = new CategoryDAO(emf);
        this.findDAO = new FindDAO(emf);
    }

    public FindDTO registerFind(Long userId, FindDTO findDTO) {
        validate(findDTO);
        User user = userDAO.getById(userId);
        Find find = FindMapper.convertToFind(findDTO, user);
        String findSpotKeyword = findDTO.getFindSpotKeyword();

        List<Long> categoryIds = findDTO.getCategoryIds();
        for (Long id : categoryIds) {
            Category category = categoryDAO.getById(id);
            find.addCategory(category);
        }

        if (findSpotKeyword != null && !findSpotKeyword.isBlank()) {
            FindSpotDTO findSpotDTO = findSpotService.getFindSpotDetails(findSpotKeyword);
            find.setFindSpot(FindSpotMapper.convertToFindSpot(findSpotDTO));
        }

        findDAO.create(find);
        logger.info("Find created: id={}, userId={}", find.getId(), userId);
        return FindMapper.convertToFindDTO(find);
    }

    public FindDTO getFindByIdAndUserId(Long userId, Long findId) {
        FindDTO findDTO = FindMapper.convertToFindDTO(findDAO.getById(findId));
        if (!findDTO.getUserId().equals(userId)) {
            throw new ApiException(404, "Find with id " + findId + " not found");
        }
        return findDTO;
    }

    public List<FindDTO> getAllFindsByUserId(Long userId) {
        userDAO.getById(userId);
        List<Find> finds = findDAO.getAllFindsByUserId(userId);
        List<FindDTO> findDTOS = new ArrayList<>();
        for (Find find : finds) {
            findDTOS.add(FindMapper.convertToFindDTO(find));
        }
        return findDTOS;
    }

    public FindDTO updateFind(Long userId, Long findId, FindDTO findDTO) {
        //Checks whether the find belongs to the user. If not -> 404.
        getFindByIdAndUserId(userId, findId);
        Find find = findDAO.getById(findId);
        if (findDTO.getDate() != null) {
            find.setDate(findDTO.getDate());
        }
        if (findDTO.getPhotoURL() != null) {
            validatePhotoURL(findDTO.getPhotoURL());
            find.setPhotoURL(findDTO.getPhotoURL());
        }
        if (findDTO.getNote() != null) {
            find.setNote(findDTO.getNote());
        }
        if (findDTO.getCategoryIds() != null) {
            if (findDTO.getCategoryIds().isEmpty()) {
                throw new ApiException(400, "A find must have at least one category");
            }
            find.getCategories().clear();
            List<Long> categoryIds = findDTO.getCategoryIds();
            for (Long id : categoryIds) {
                Category category = categoryDAO.getById(id);
                find.addCategory(category);
            }
        }

        String findSpotKeyword = findDTO.getFindSpotKeyword();
        if (findSpotKeyword != null && !findSpotKeyword.isBlank()) {
            FindSpotDTO findSpotDTO = findSpotService.getFindSpotDetails(findSpotKeyword);
            find.setFindSpot(FindSpotMapper.convertToFindSpot(findSpotDTO));
        }

        findDAO.update(find);
        return getFindByIdAndUserId(userId, findId);
    }

    public void deleteFind(Long userId, Long findId) {
        getFindByIdAndUserId(userId, findId);
        findDAO.delete(findId);
    }

    private void validate(FindDTO findDTO) {
        List<Long> categoryIds = findDTO.getCategoryIds();
        if (categoryIds == null || categoryIds.isEmpty()) {
            throw new ApiException(400, "A find must have at least one category");
        }
        if (findDTO.getDate() == null) {
            throw new ApiException(400, "Date is required");
        }
        if (findDTO.getPhotoURL() == null || findDTO.getPhotoURL().isBlank()) {
            throw new ApiException(400, "Photo URL is required");
        }
        validatePhotoURL(findDTO.getPhotoURL());
    }

    private void validatePhotoURL(String photoURL) {
        if (photoURL.length() > 255) {
            throw new ApiException(400, "Photo URL is too long (max 255 characters)");
        }
        try {
            URI uri = new URI(photoURL);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
                throw new ApiException(400, "Photo URL must be a valid https link");
            }
        } catch (URISyntaxException e) {
            throw new ApiException(400, "Photo URL must be a valid https link");
        }
    }
}
