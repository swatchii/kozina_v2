package ma.kouzina.api.shopping;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShoppingListRepository extends JpaRepository<ShoppingList, Long> {

    Optional<ShoppingList> findByMealPlanId(Long mealPlanId);

    @Query("select i from ShoppingListItem i where i.shoppingList.id = :listId order by i.sortOrder asc, i.id asc")
    List<ShoppingListItem> findItems(@Param("listId") Long listId);

    @Query("select i from ShoppingListItem i where i.id = :itemId and i.shoppingList.id = :listId")
    Optional<ShoppingListItem> findItem(@Param("listId") Long listId, @Param("itemId") Long itemId);

    /** Bulk delete runs immediately, so re-inserting the same ingredients cannot hit the unique index. */
    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("delete from ShoppingListItem i where i.shoppingList.id = :listId")
    void deleteItems(@Param("listId") Long listId);

    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("delete from ShoppingListItem i where i.shoppingList.id = :listId and i.custom = false")
    void deleteGeneratedItems(@Param("listId") Long listId);
}
