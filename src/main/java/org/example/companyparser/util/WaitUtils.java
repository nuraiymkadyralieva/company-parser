package org.example.companyparser.util;

import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Вспомогательные методы ожидания для Selenium.
 */
public final class WaitUtils {

    private WaitUtils() {
    }

    public static WebElement waitVisible(WebDriver driver, By by, int seconds) {
        return new WebDriverWait(driver, Duration.ofSeconds(seconds))
                .until(ExpectedConditions.visibilityOfElementLocated(by));
    }

    public static WebElement waitClickable(WebDriver driver, By by, int seconds) {
        return new WebDriverWait(driver, Duration.ofSeconds(seconds))
                .until(ExpectedConditions.elementToBeClickable(by));
    }

    public static List<WebElement> waitAllVisible(WebDriver driver, By by, int seconds) {
        return new WebDriverWait(driver, Duration.ofSeconds(seconds))
                .until(ExpectedConditions.visibilityOfAllElementsLocatedBy(by));
    }

    public static Optional<WebElement> findOptional(WebDriver driver, By by) {
        try {
            List<WebElement> elements = driver.findElements(by);
            if (elements == null || elements.isEmpty()) {
                return Optional.empty();
            }

            WebElement element = elements.get(0);
            if (element == null || !element.isDisplayed()) {
                return Optional.empty();
            }

            return Optional.of(element);
        } catch (NoSuchElementException | StaleElementReferenceException | TimeoutException exception) {
            return Optional.empty();
        }
    }

    public static boolean waitPageReady(WebDriver driver, int seconds) {
        try {
            return new WebDriverWait(driver, Duration.ofSeconds(seconds))
                    .until(webDriver -> {
                        Object readyState = ((JavascriptExecutor) webDriver).executeScript("return document.readyState");
                        return "complete".equals(String.valueOf(readyState));
                    });
        } catch (Exception exception) {
            return false;
        }
    }
}
