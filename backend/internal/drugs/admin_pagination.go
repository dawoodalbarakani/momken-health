package drugs

import (
	"errors"
	"net/url"
	"strconv"
	"strings"
)

func parseAuditQuery(values url.Values) (page, pageSize int, query string, err error) {
	page, pageSize = 1, 50
	if raw := values.Get("page"); raw != "" {
		page, err = strconv.Atoi(raw)
		if err != nil || page < 1 || page > 1_000_000 {
			return 0, 0, "", errors.New("page must be between 1 and 1000000")
		}
	}
	if raw := values.Get("page_size"); raw != "" {
		pageSize, err = strconv.Atoi(raw)
		if err != nil || pageSize < 1 || pageSize > 200 {
			return 0, 0, "", errors.New("page_size must be between 1 and 200")
		}
	}
	query = strings.TrimSpace(values.Get("q"))
	if len(query) > 120 {
		return 0, 0, "", errors.New("q must be at most 120 bytes")
	}
	return page, pageSize, query, nil
}

func parseAdminListQuery(values url.Values) (page, pageSize int, query string, err error) {
	page, pageSize = 1, 50
	if raw := values.Get("page"); raw != "" {
		page, err = strconv.Atoi(raw)
		if err != nil || page < 1 || page > 1000000 {
			return 0, 0, "", errors.New("invalid page")
		}
	}
	if raw := values.Get("page_size"); raw != "" {
		pageSize, err = strconv.Atoi(raw)
		if err != nil || pageSize < 1 || pageSize > 200 {
			return 0, 0, "", errors.New("invalid page_size")
		}
	}
	query = strings.TrimSpace(values.Get("q"))
	if len(query) > 120 {
		return 0, 0, "", errors.New("q too long")
	}
	return page, pageSize, query, nil
}
